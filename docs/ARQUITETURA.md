# NexSite: arquitetura, banco de dados e infraestrutura

Este documento explica **como o NexSite é montado e onde ele roda**, nos tópicos de Banco de Dados e de Sistemas Distribuídos. As funcionalidades e o passo a passo para rodar estão no [README](../README.md).

- Site publicado: https://nexsite.gustavofdoutor.workers.dev
- API publicada: https://nexsite-api.onrender.com/api (saúde: https://nexsite-api.onrender.com/actuator/health)

---

## Visão geral

O NexSite tem **três partes, cada uma num provedor diferente**, que só conversam pela rede:

```mermaid
flowchart LR
    U["Navegador<br/>(computador ou celular)"]
    subgraph CF["Cloudflare (rede de borda, CDN)"]
        S["Site estático<br/>HTML, CSS e JS<br/>pasta frontend/"]
    end
    subgraph RD["Render (container Docker, Virginia - EUA)"]
        A["API REST<br/>Spring Boot 4 / Java 21<br/>pasta backend/"]
    end
    subgraph NE["Neon (PostgreSQL gerenciado, AWS Virginia - EUA)"]
        B[("Banco PostgreSQL")]
    end
    G["GitHub<br/>repositório NexSite"]

    U -- "HTTPS: páginas, CSS, JS" --> S
    U -- "HTTPS + JSON (fetch)<br/>Authorization: Bearer token" --> A
    A -- "JDBC sobre TLS<br/>(sslmode=require)" --> B
    G -. "push na main:<br/>publica de novo sozinho" .-> CF
    G -. "push na main:<br/>monta a imagem e publica" .-> RD
```

| Parte | O que é | Onde roda | Por que assim |
|---|---|---|---|
| **Site** (front-end) | HTML, CSS e JavaScript puros, sem framework | Cloudflare Workers (arquivos estáticos) | Não tem código no servidor: o Cloudflare só entrega arquivos, de vários lugares do mundo, rápido e de graça |
| **API** (back-end) | Spring Boot 4, Java 21, em container Docker | Render (Web Service, plano grátis) | É a única parte que tem regras de negócio e a única que fala com o banco |
| **Banco** | PostgreSQL | Neon (plano grátis) | Banco relacional gerenciado: o Neon cuida do servidor, das atualizações e do histórico para restauração |

No PC de desenvolvimento, as mesmas três partes rodam juntas: o site pelo `jwebserver` (porta 5500), a API pelo Maven (porta 8080) e o PostgreSQL 18 instalado (bancos `nexsite_db` e `nexsite_test`). O `frontend/js/config.js` escolhe sozinho qual API usar: a do PC quando o site é aberto no PC ou na rede de casa, ou a do Render quando é o site publicado.

---

# Parte 1: Banco de dados

## 1.1 Plataforma

- **SGBD:** PostgreSQL (relacional, com transações ACID, chaves estrangeiras e restrições de valor único).
- **Em produção:** [Neon](https://neon.tech), PostgreSQL gerenciado (*DBaaS*) na AWS, região *US East (N. Virginia)*, a mesma região da API no Render, para a distância entre os dois ser pequena.
- **No PC:** PostgreSQL 18 com dois bancos: `nexsite_db` (para usar o site no PC) e `nexsite_test` (só para os testes automáticos, que apagam tudo a cada execução).
- **Acesso:** JPA/Hibernate 7 (o mapeamento objeto-relacional) com Spring Data JPA, mais o driver JDBC do PostgreSQL.

## 1.2 Single-tenant ou multi-tenant?

O NexSite é **single-tenant**: **um banco e um esquema (`public`) para o site inteiro**.

- *Multi-tenant* é quando um mesmo sistema atende vários **clientes independentes** (por exemplo, várias escolas, cada uma com os próprios alunos), e os dados de um cliente nunca podem aparecer para outro. Para isso, os dados de cada cliente ficam num banco separado, num esquema separado ou com uma coluna `tenant_id` em todas as tabelas.
- No NexSite isso não se aplica: as empresas **não são clientes isolados**, são **anunciantes de um mesmo catálogo público**, que qualquer pessoa vê e compara. Os dados são compartilhados de propósito.
- O que existe é **isolamento por conta**, feito na aplicação: cada empresa só lê e edita os próprios dados. A API descobre a empresa pelo token de quem está logado (`/api/empresas/minha`), nunca por um id enviado pelo navegador. O mesmo vale para os favoritos e as avaliações de cada pessoa.
- **Se um dia virasse multi-tenant** (por exemplo, um NexSite para cada cidade, com catálogos separados), o caminho mais simples seria uma coluna `cidade_id`/`tenant_id` nas tabelas principais, com o filtro aplicado em todas as consultas.

## 1.3 Modelagem

São **10 tabelas**. Os nomes e as colunas abaixo são os reais (as tabelas são criadas a partir das classes do pacote `model`).

```mermaid
erDiagram
    usuarios ||--o| empresas : "responsável por"
    usuarios ||--o{ sessoes : "tem"
    usuarios ||--o{ favoritos : "marca"
    usuarios ||--o{ avaliacoes : "escreve"
    usuarios ||--o{ denuncias : "faz"
    usuarios ||--o{ denuncias_empresa : "faz"
    empresas ||--o{ empresa_categorias_adicionais : "tem"
    empresas ||--o{ favoritos : "recebe"
    empresas ||--o{ avaliacoes : "recebe"
    empresas ||--o{ fotos_empresa : "tem"
    empresas ||--o{ denuncias_empresa : "recebe"
    empresas ||--o{ metricas_empresa : "tem por dia"
    avaliacoes ||--o{ denuncias : "recebe"

    usuarios {
        bigint id PK
        varchar nome
        varchar email UK "único, minúsculo"
        varchar senha "hash BCrypt"
        varchar tipo_perfil "USUARIO, EMPRESA ou ADMIN"
        boolean ativo
        boolean suspensa
    }
    empresas {
        bigint id PK
        bigint usuario_id FK "a conta da empresa"
        varchar cnpj UK "único, não editável"
        varchar categoria
        varchar tipo
        varchar cidade
        varchar estado "UF"
        numeric preco_min "10,2"
        numeric preco_max "10,2"
        varchar descricao "até 300"
        varchar site
        varchar telefone "só dígitos"
        varchar plano "GRATUITO, NORMAL ou PATROCINADO"
        timestamp gratis_ate
        boolean visivel
        boolean patrocinada
        bigint logo_id
        timestamp criado_em
    }
    empresa_categorias_adicionais {
        bigint empresa_id PK, FK
        varchar categoria PK
    }
    sessoes {
        bigint id PK
        varchar token_hash UK "SHA-256 do token"
        bigint usuario_id FK
        timestamp criada_em
        timestamp expira_em "30 dias"
    }
    favoritos {
        bigint id PK
        bigint usuario_id FK
        bigint empresa_id FK
        timestamp criado_em
    }
    avaliacoes {
        bigint id PK
        bigint empresa_id FK
        bigint autor_id FK
        int nota "1 a 5"
        varchar comentario "até 1000"
        boolean oculta
        timestamp criado_em
        timestamp atualizado_em
    }
    fotos_empresa {
        bigint id PK
        bigint empresa_id FK
        boolean logo
        varchar content_type
        bytea conteudo "a imagem"
        int largura
        int altura
        timestamp criada_em
    }
    denuncias {
        bigint id PK
        bigint avaliacao_id FK
        bigint autor_id FK
        varchar motivo
        varchar detalhe
        boolean resolvida
        timestamp criada_em
    }
    denuncias_empresa {
        bigint id PK
        bigint empresa_id FK
        bigint autor_id FK
        varchar motivo
        varchar detalhe
        boolean resolvida
        timestamp criada_em
    }
    metricas_empresa {
        bigint id PK
        bigint empresa_id FK
        date dia
        int visitas
        int cliques_site
        int cliques_whatsapp
        int cliques_ligar
    }
```

**Decisões de modelagem**

- **Uma tabela de contas para os três perfis** (`usuarios.tipo_perfil`): pessoa, empresa e administrador entram pelo mesmo login. Os dados do anúncio ficam em `empresas`, ligada 1 para 1 à conta. O nome da empresa é o `nome` da conta.
- **Regras garantidas pelo próprio banco**, não só pelo Java. Assim valem mesmo com dois pedidos chegando ao mesmo tempo:

  | Restrição | Garante |
  |---|---|
  | `usuarios.email` único | um e-mail por conta |
  | `empresas.cnpj` único | um CNPJ por empresa |
  | `uk_avaliacao_empresa_autor (empresa_id, autor_id)` | uma avaliação por pessoa em cada empresa (avaliar de novo edita a mesma) |
  | `uk_favorito_usuario_empresa (usuario_id, empresa_id)` | favoritar duas vezes não duplica |
  | `uk_denuncia_avaliacao_autor (avaliacao_id, autor_id)` | uma denúncia por conta em cada avaliação |
  | `uk_metrica_empresa_dia (empresa_id, dia)` | uma linha de visitas e cliques por empresa por dia |
  | chave primária `(empresa_id, categoria)` | a mesma categoria adicional não se repete |
  | `sessoes.token_hash` único | cada sessão tem um token diferente |

  Exemplo testado: 20 cadastros com o mesmo CNPJ chegando juntos geram 1 conta e 19 respostas "Este CNPJ já está cadastrado.". A API reconhece a recusa do banco pelo código SQLSTATE `23505`, que é o mesmo em qualquer idioma do PostgreSQL.
- **Índices:** além dos que o PostgreSQL cria para as chaves primárias e as restrições acima, há `ix_foto_empresa (empresa_id)` e `ix_denuncia_empresa_pendente (empresa_id, resolvida)`.
- **Exclusão em cascata no banco** (`ON DELETE CASCADE`) em fotos e denúncias: se a empresa ou a avaliação some, o que depende dela some junto.
- **Exclusão lógica em vez de apagar:** conta inativa ou suspensa (`ativo`, `suspensa`), avaliação oculta (`oculta`) e denúncia resolvida (`resolvida`). Isso pode ser desfeito e mantém o histórico. Só as fotos que o admin remove são apagadas de vez.
- **Listas fixas guardadas como texto** (`categoria`, `tipo`, `estado`, `plano`, `motivo`): o banco guarda `"TECNOLOGIA"`, e não o número `3`. Assim, mudar a ordem no Java não bagunça os dados.
- **Dinheiro em `numeric(10,2)`**, nunca em ponto flutuante.
- **Datas em UTC** (`timestamp`), convertidas para o horário de Brasília só na tela.
- **Imagens dentro do banco** (`bytea`): o logo e até 6 fotos por empresa, já reduzidas pelo servidor (logo até 400 px, fotos até 1600 px). Assim, o backup do banco leva as imagens junto e não é preciso um segundo serviço de arquivos. A troca é que isso aumenta o banco. Num site maior, as imagens iriam para um armazenamento de objetos (S3, R2), e o banco guardaria só o endereço delas.
- **Métricas agregadas por dia** (`metricas_empresa`): cada visita ou clique soma 1 na linha do dia, em vez de gravar uma linha por evento. A tabela cresce no máximo 1 linha por empresa por dia.

## 1.4 Arquitetura de acesso ao banco

- **Só a API acessa o banco.** O navegador nunca fala com o PostgreSQL. Ele chama a API, que confere quem é, valida e só então consulta.
- **Camada Repository** (Spring Data JPA): as consultas simples saem do nome do método (`existsByEmail`, `findByTokenHash`). A **busca com filtros** é montada com a *Criteria API* (`EmpresaSpecs`): texto, categorias, tipo, estado, cidade, faixa de preço, nota mínima e ordenação, tudo virando **um único SQL** com paginação (`LIMIT`/`OFFSET`) feita no banco.
- **Ranking "Mais bem avaliadas"** em SQL: é uma média ponderada (bayesiana), *(soma das notas + 5 × média do site) ÷ (nº de avaliações + 5)*, para uma empresa com uma única nota 5 não passar na frente de outra com dezenas de avaliações boas. A mesma fórmula existe em Java (`RankingNotas`), e um teste de integração confere que os dois dão o mesmo resultado.
- **Transações** (`@Transactional`): cada ação que grava mais de uma coisa é tudo ou nada (por exemplo, trocar a senha e encerrar as outras sessões). As leituras usam `readOnly = true`.
- **Consultas sempre parametrizadas** (JPA): o texto digitado nunca vira parte do SQL, então não há *SQL injection*.

## 1.5 Infraestrutura do banco

| | Produção (Neon) | PC |
|---|---|---|
| Servidor | PostgreSQL gerenciado, na nuvem (AWS N. Virginia) | PostgreSQL 18 instalado no Windows |
| Bancos | 1 (o do site publicado) | `nexsite_db` (uso) e `nexsite_test` (testes) |
| Conexão | direta (sem o *pooler* do Neon), com TLS obrigatório | `localhost:5432` |
| Pool de conexões | HikariCP, dentro da API (padrão do Spring Boot) | o mesmo |
| Criação das tabelas | feita pelo Hibernate a partir das classes; em produção hoje ele só **confere** (`DDL_AUTO=validate`) e não muda nada | `update` (cria o que faltar) |
| Plano | grátis: o processamento "dorme" sem uso e acorda no primeiro acesso | — |

**Limitação conhecida:** não há **migrações versionadas** (Flyway ou Liquibase). Mudanças nas tabelas são aplicadas pelo Hibernate (`update`) e depois travadas com `validate`. Num sistema maior, cada mudança seria um arquivo SQL numerado (`V2__adiciona_coluna.sql`), aplicado na ordem e registrado no próprio banco.

## 1.6 Backup e restauração

São duas camadas:

1. **Do provedor (Neon):** o Neon guarda o histórico de alterações e permite **voltar o banco a um momento recente** (*point-in-time restore*, no painel do Neon, em *Restore*). No plano grátis, esse período é curto. Isso protege contra um erro recente, como dados apagados por engano.
2. **Cópia própria, fora do provedor:** o script [`scripts/backup-banco.ps1`](../scripts/backup-banco.ps1) usa o `pg_dump` (que vem com o PostgreSQL) e grava em `backups/` um arquivo no formato do PostgreSQL (compactado e com as imagens). Ele guarda os 10 mais novos. Isso protege contra problemas no próprio provedor (conta perdida, projeto apagado) e serve para levar os dados para outro lugar.

```powershell
# banco do PC (usa o backend\.env)
powershell -ExecutionPolicy Bypass -File scripts\backup-banco.ps1

# banco publicado (Neon): HOST e USUARIO estão no painel do Neon (Connect); a senha é perguntada sem aparecer
powershell -ExecutionPolicy Bypass -File scripts\backup-banco.ps1 -Url "jdbc:postgresql://HOST/neondb?sslmode=require" -Usuario USUARIO

# conferir um backup: restaura num banco novo do PC e mostra quantas linhas tem cada tabela
powershell -ExecutionPolicy Bypass -File scripts\restaurar-banco.ps1 -Arquivo backups\ARQUIVO.dump -Destino nexsite_restaurado
```

- A senha nunca fica no script nem no arquivo de backup: ela vem do `backend\.env`, de variável de ambiente ou é digitada, e só existe enquanto o comando roda.
- `backups/` está no `.gitignore`: o backup tem dados das contas (e-mails e hashes de senha) e nunca vai para o GitHub.
- O `restaurar-banco.ps1` só restaura **no PostgreSQL do PC**, recusa o `nexsite_test` e pede confirmação antes de sobrescrever o `nexsite_db`. Para voltar o banco publicado, use o *Restore* do Neon.
- **Um backup só vale se restaura:** por isso o script de restauração mostra a contagem de linhas de cada tabela, para comparar com o banco de origem.
- **Rotina sugerida:** um backup antes de cada mudança grande e um por semana. O Agendador de Tarefas do Windows pode rodar o comando sozinho.

## 1.7 Segurança dos dados

| Ameaça | Proteção no NexSite |
|---|---|
| Vazamento de senhas | Senhas com **BCrypt** (hash lento e com *salt*): nem quem lê o banco descobre a senha |
| Roubo do banco revelar sessões | O token de login é aleatório (`SecureRandom`, 256 bits) e o banco guarda só o **hash SHA-256** dele: com uma cópia do banco não dá para entrar na conta de ninguém |
| Senha do banco no GitHub | A senha vem do `backend/.env` (no `.gitignore`) ou de variável de ambiente no Render; nunca de arquivo versionado |
| Espionagem na rede | Conexão API → Neon com **TLS obrigatório** (`sslmode=require`) |
| SQL injection | Todas as consultas são parametrizadas (JPA/Criteria) |
| Testes apagarem dados reais | Os testes só rodam se o nome do banco terminar em `_test`; senão param antes de apagar qualquer coisa |
| Dados demais expostos | A API devolve DTOs (só os campos necessários): o perfil público não mostra CNPJ nem e-mail; as avaliações mostram o nome abreviado ("Ana S.") |
| Excesso de privilégio | A API só lê e grava pelas próprias rotas; o painel do admin é protegido por perfil (403 para quem não é ADMIN) |
| Dados inconsistentes | Restrições de valor único, chaves estrangeiras e `NOT NULL` no próprio banco (seção 1.3) |

---

# Parte 2: Sistemas distribuídos

## 2.1 A aplicação

O NexSite é um **sistema cliente-servidor distribuído em três nós**, cada um num provedor diferente: o navegador baixa o site do Cloudflare e conversa com a API no Render, que guarda os dados no Neon. Não há estado compartilhado em memória entre as partes. Tudo passa pela rede, por HTTP ou JDBC.

## 2.2 Arquitetura e camadas

A API segue a **arquitetura em camadas**. Cada camada só conversa com a de baixo:

```mermaid
flowchart TB
    N["Navegador: js/nucleo.js + js da página (fetch)"] --> F
    subgraph API["API Spring Boot"]
        F["Filtros: log de cada pedido (LogRequisicoes), CORS"] --> C
        C["Controllers (controller/)<br/>rotas HTTP, lê o token do cabeçalho"] --> S
        S["Services (service/)<br/>regras de negócio, permissões, transações"] --> R
        R["Repositories (repository/)<br/>Spring Data JPA + Criteria (EmpresaSpecs)"]
        E["GlobalExceptionHandler<br/>todo erro vira {erro: mensagem}"]
        C -.-> E
        S -.-> E
    end
    R --> B[("PostgreSQL")]
```

| Camada | Pacote | Papel |
|---|---|---|
| Apresentação | `frontend/` | Telas em HTML/CSS; `js/nucleo.js` (comum) e um arquivo por página chamam a API e montam a tela (sempre com `textContent`) |
| Controller | `controller/` | Recebe o pedido HTTP, valida o formato (`@Valid` nos DTOs) e chama o service |
| Service | `service/` | Regras: quem pode fazer o quê, planos, ranking, limite de tentativas, sessões |
| Repository | `repository/` | Consultas ao banco |
| Modelo | `model/` | As tabelas como classes (entidades JPA) |
| DTO | `dto/` | O que entra e o que sai da API (nunca a entidade inteira) |
| Utilitários | `util/` | CNPJ, telefone/site, nomes, imagens, municípios do IBGE |

## 2.3 Componentes

| Componente | Tecnologia | Responsabilidade |
|---|---|---|
| Site | HTML, CSS, JS puros | 12 páginas mais a página 404, versão celular "aplicativo" |
| API | Spring Boot 4.1, Java 21, Tomcat embutido | 43 rotas REST |
| Banco | PostgreSQL | 10 tabelas |
| CDN / borda | Cloudflare Workers (*static assets*) | entrega o site e aplica cabeçalhos de segurança (`frontend/_headers`) |
| Hospedagem da API | Render (Docker) | monta a imagem, roda o container, HTTPS, Health Check, logs |
| Repositório e CI/CD | GitHub | cada push na `main` publica o site e a API |

## 2.4 Serviços e integrações

- **Um serviço de back-end (API REST)**, organizado por recurso: `auth` (cadastro, login, logout), `empresas` (busca, perfil, minha empresa, plano, fotos, desempenho), `avaliacoes`, `favoritos`, `conta`, `denuncias`, `admin`. A lista completa está no README, em "API (resumo)".
- **Integração site ↔ API:** por HTTP/JSON. O site não acessa o banco nem guarda regra de negócio. Mesmo que alguém altere o JS no navegador, a API confere tudo de novo.
- **Integração API ↔ banco:** JDBC com pool de conexões (HikariCP).
- **Dados externos:** a lista de municípios do IBGE fica num arquivo dentro da API (`municipios-ibge.csv`), em vez de ser consultada na hora. Assim a API não depende de outro serviço estar no ar.
- **Arquitetura monolítica modular, não microsserviços:** para o tamanho do NexSite, um único serviço com camadas bem separadas é mais simples de manter, testar e publicar. Se crescesse, as partes com fronteira clara (por exemplo, métricas e imagens) seriam as primeiras candidatas a virar serviços separados.

## 2.5 Protocolos

| Entre | Protocolo | Detalhes |
|---|---|---|
| Navegador → Cloudflare | HTTPS (TLS) | arquivos estáticos; cabeçalhos `X-Frame-Options: DENY`, `frame-ancestors 'none'`, `nosniff`, `Referrer-Policy` |
| Navegador → API | HTTPS (TLS), REST, JSON (UTF-8) | métodos GET, POST, PUT e DELETE; respostas com o código HTTP certo (200, 204, 400, 401, 403, 404, 409, 413, 429, 500); imagens por `multipart/form-data` |
| Autenticação | cabeçalho `Authorization: Bearer <token>` | sem cookies: o token fica no `sessionStorage` (ou no `localStorage` com "Lembrar de mim") |
| Origem cruzada | CORS | a API só aceita chamadas do navegador vindas do endereço do site (`CORS_ORIGENS`) |
| Limite de tentativas | HTTP 429 + `Retry-After` | diz em quantos segundos tentar de novo |
| API → banco | JDBC (protocolo do PostgreSQL) sobre TLS | `sslmode=require` |
| GitHub → Render/Cloudflare | *webhooks* (HTTPS) | avisam que houve push e disparam a nova publicação |

## 2.6 Provisionamento

Toda a infraestrutura é descrita em arquivos do repositório (**infraestrutura como código**, em versão simples):

- **`backend/Dockerfile`**, a receita da API, em duas etapas (*multi-stage build*):
  1. a imagem `maven:3.9-eclipse-temurin-21` compila e gera o `.jar`;
  2. a imagem final `eclipse-temurin:21-jre` leva só o Java e o `.jar` (sem Maven nem código-fonte) e roda com um **usuário sem poderes de administrador** (`nexsite`, uid 1001), com memória ajustada aos 512 MB do plano grátis.
- **`wrangler.jsonc`**, a configuração do site no Cloudflare: publica a pasta `frontend` e usa a `404.html` para endereços que não existem.
- **Configuração por variáveis de ambiente** (*12-factor*): banco (`DB_URL`, `DB_USER`, `DB_PASSWORD`), `DDL_AUTO`, `CORS_ORIGENS`, `FORWARD_HEADERS`, admin inicial (`ADMIN_EMAIL`, `ADMIN_SENHA`), `PORT`. A mesma imagem roda no PC ou no Render; só mudam as variáveis.
- **Publicação contínua (CD):** push na `main` → o Render monta a imagem e troca a versão; o Cloudflare publica o site. Os testes (313) rodam no PC antes do push, porque precisam do banco de testes local.

## 2.7 Orquestração

- **Não há Kubernetes nem Docker Compose em produção:** quem orquestra é o **Render**, uma plataforma gerenciada (*PaaS*). Ele:
  - **inicia** o container e passa a porta (`PORT`);
  - **confere a saúde** (*Health Check*) no endereço `/actuator/health` e só manda tráfego para a versão nova quando ela responde `UP`, o que dá **publicação sem tempo fora do ar**;
  - **reinicia** o container se ele cair;
  - **desliga** o container após cerca de 15 minutos sem uso e o religa no próximo acesso (plano grátis). O site mostra o aviso "O servidor está ligando…" enquanto isso.
- **A API é quase sem estado (*stateless*):** as sessões ficam no banco, e não na memória. Por isso, daria para rodar **várias cópias da API** atrás de um balanceador, e qualquer cópia atenderia qualquer pessoa.
- **O que não está pronto para várias cópias:** o **limite de tentativas de login** fica na memória de cada cópia (`LoginAttemptService`). Com 3 cópias, alguém poderia tentar 3 × 5 senhas antes do bloqueio. Para escalar, esse contador iria para um armazenamento compartilhado (Redis, ou uma tabela no próprio PostgreSQL).
- **Proxy reverso:** o Render recebe o HTTPS e repassa para a API. Com `FORWARD_HEADERS=native`, a API lê o IP real da pessoa no cabeçalho `X-Forwarded-For`, que o limite de tentativas usa.

## 2.8 Observabilidade

| Sinal | Como o NexSite faz |
|---|---|
| **Saúde** | `GET /actuator/health` (Spring Boot Actuator) responde `{"status":"UP"}` quando a API está no ar **e consegue falar com o banco**, ou 503 (`DOWN`) se o banco cair. Não mostra detalhes (nome do banco, disco). Os outros endpoints do Actuator (variáveis, *beans*, *heap dump*) ficam desligados. O Render usa esse endereço no Health Check |
| **Logs de acesso** | Cada pedido gera uma linha: `GET /api/empresas 200 35ms` (método, caminho, código e tempo). Pedidos acima de 2 s saem como aviso: `... (lento)`. Ficam de fora a parte depois do `?` (buscas, e-mails), o corpo e o token. Ficam nos *Logs* do painel do Render |
| **Logs de erro** | Erros inesperados vão para o log com o detalhe técnico completo, mas quem chamou recebe só `{"erro": "Erro interno. Tente novamente."}` |
| **Auditoria** | Cada ação do admin (suspender, ocultar, trocar plano, remover foto, encerrar grátis) fica no log com o e-mail do admin |
| **Métricas de negócio** | Visitas e cliques (site, WhatsApp, ligar) por empresa por dia, mostrados no painel "Desempenho" da empresa |
| **Métricas de máquina** | CPU, memória e tráfego do container no painel do Render; uso do banco no painel do Neon |

**O que um sistema maior teria a mais:** logs estruturados (JSON) enviados para um serviço central, métricas no formato Prometheus (`/actuator/prometheus`) com painéis no Grafana, alertas e rastreamento distribuído (*tracing*, OpenTelemetry) com um id que segue o pedido do navegador até o banco.

## 2.9 Segurança

| Camada | Proteção |
|---|---|
| Transporte | HTTPS em tudo (Cloudflare e Render); TLS também entre a API e o banco |
| Autenticação | Senha com BCrypt; token de sessão aleatório de 256 bits, guardado só como hash SHA-256 e válido por 30 dias; logout apaga a sessão; trocar a senha encerra as sessões dos outros aparelhos |
| Força bruta | Limite de tentativas: 5 senhas erradas por e-mail ou 20 por IP em 15 minutos → bloqueio com HTTP 429 |
| Autorização | Cada rota confere o perfil (pessoa, empresa, admin) e o dono do dado; a empresa só edita a própria empresa; o CNPJ não é editável |
| Validação | Tudo validado de novo no servidor (Bean Validation + regras nos services), inclusive CNPJ (dígitos verificadores), preços, notas e tamanhos |
| Navegador (XSS) | Todo dado vindo da API entra na página com `textContent`, nunca `innerHTML`; cabeçalhos contra *clickjacking* e *MIME sniffing* |
| Origem | CORS só para o endereço do site |
| Uploads | Só JPEG/PNG de até 2 MB; o tipo é conferido pelo conteúdo do arquivo, e a imagem é regravada (tira localização e qualquer coisa escondida); a imagem volta com uma CSP que não deixa rodar nada |
| Erros | Nenhum detalhe técnico vai para quem chamou; tudo sai no formato `{"erro": ...}` |
| Container | Roda com usuário sem poderes de administrador; a imagem final não tem compilador nem código-fonte |
| Segredos | Senhas do banco e do admin só em variáveis de ambiente (Render) ou no `backend/.env` (fora do Git) |
| Observabilidade | O `/actuator` só expõe a saúde, sem detalhes; os logs não guardam token, corpo do pedido nem parâmetros de busca |

---

## Testes que comprovam o que está aqui

- **Restrições do banco e pedidos simultâneos:** `GlobalExceptionHandlerTest` (código 23505 em português e inglês) e o teste com 20 cadastros simultâneos do mesmo CNPJ.
- **Ranking SQL = Java:** `RankingParidadeTest`.
- **Sessões no banco:** `SessaoPersistenciaTest`, `SessaoServiceTest`.
- **Saúde e logs:** `ObservabilidadeTest` (o `/actuator/health` responde UP sem detalhes, os outros endpoints ficam fechados e cada pedido gera a linha de log sem o que vem depois do `?`).
- **Fluxo completo pela rede:** `FluxoCompletoSistemaTest`, com 17 etapas.

Para rodar: veja a seção "Testes" do [README](../README.md).
