# NexSite

Plataforma onde empresas se anunciam e pessoas descobrem negócios que ainda não conheciam.

> *"Enquanto o Google ajuda você a achar o que já procura, o NexSite ajuda você a descobrir o que ainda não conhecia."*

## Guia para a avaliação

Onde está cada item pedido no Projeto Integrador, separado por disciplina. Cada link abre o documento já na parte certa.

### Ver funcionando

> O primeiro acesso do dia pode levar **até 3 minutos**: a API fica num plano gratuito e "dorme" quando ninguém usa. Depois disso, responde na hora.

| Link | O que mostra |
|---|---|
| [Página inicial](https://nexsite.gustavofdoutor.workers.dev) | Categorias, destaques e novidades para descobrir empresas |
| [Busca já filtrada](https://nexsite.gustavofdoutor.workers.dev/busca?categorias=ALIMENTACAO&ordem=melhores) | Filtros guardados no endereço e o ranking "Mais bem avaliadas", que pesa a quantidade de avaliações |
| [Perfil de uma empresa](https://nexsite.gustavofdoutor.workers.dev/perfil?id=1) | Fotos, preços, contatos e avaliações (empresa fictícia, de demonstração) |
| [Saúde da API](https://nexsite-api.onrender.com/actuator/health) | `{"status":"UP"}` quando a API está no ar e consegue falar com o banco |
| [Versão no ar (`v1.1.1`)](https://github.com/GustavoFDoutor/NexSite/releases/tag/v1.1.1) | A versão publicada, auditada antes de ser liberada |

### Interação Humano-Computador (IHC)

| Pedido | Onde está |
|---|---|
| Análise contextual e modelo de usuário | [1. Análise contextual](docs/ihc/1-analise-contextual.md) |
| Modelagem de tarefas e projeto de diálogo | [2. Tarefas e diálogo](docs/ihc/2-tarefas-e-dialogo.md) |
| Prototipação e apresentação visual (baixa, média e alta fidelidade) | [3. Protótipos](docs/ihc/3-prototipos.md) e as imagens em [`docs/ihc/prototipos`](docs/ihc/prototipos) |
| Heurísticas de Nielsen | [4. Heurísticas de Nielsen](docs/ihc/4-heuristicas-nielsen.md) |
| Acessibilidade | [5. Acessibilidade](docs/ihc/5-acessibilidade.md) |

### Gerência de Configuração e Mudanças (MCS)

| Pedido | Onde está |
|---|---|
| Registro e classificação dos pedidos de mudança (mínimo de 5) | [Classificação](docs/mcs/2-pedidos-de-mudanca.md#22-classificação) e o [registro dos 20 pedidos](docs/mcs/2-pedidos-de-mudanca.md#24-registro-dos-pedidos), CR-01 a CR-20 |
| Avaliação de impacto e fluxo de aprovação do CCB | [Fluxo de um pedido](docs/mcs/2-pedidos-de-mudanca.md#21-fluxo-de-um-pedido), [avaliação de impacto](docs/mcs/2-pedidos-de-mudanca.md#23-avaliação-de-impacto) e as [atas das reuniões do CCB](docs/mcs/2-pedidos-de-mudanca.md#25-ata-das-reuniões-do-ccb) |
| Controle de versão e itens de configuração (ICs) | [Itens de configuração](docs/mcs/1-plano-de-configuracao.md#12-itens-de-configuração-ics), [versionamento](docs/mcs/1-plano-de-configuracao.md#13-versionamento), [branches](docs/mcs/1-plano-de-configuracao.md#14-branches) e as [versões publicadas](https://github.com/GustavoFDoutor/NexSite/releases) |
| Qualidade de código, modularização e documentação técnica | [3. Qualidade e documentação](docs/mcs/3-qualidade-e-documentacao.md) e a [arquitetura](docs/ARQUITETURA.md) |
| Auditoria e testes de regressão | [4. Auditoria e regressão](docs/mcs/4-auditoria-e-regressao.md), com a [auditoria da `v1.1.1`](docs/mcs/4-auditoria-e-regressao.md#48-auditoria-da-versão-v111-antes-da-liberação) |
| Commits | [Histórico da `main`](https://github.com/GustavoFDoutor/NexSite/commits/main) |
| Branches | [Todas as branches](https://github.com/GustavoFDoutor/NexSite/branches/all) (`cr/...`, `docs/...`, `fix/...`) |
| Pull requests | [Todos os pull requests](https://github.com/GustavoFDoutor/NexSite/pulls?q=is%3Apr), com revisão, aprovação e checks |

Resumo do processo: [docs/mcs/README.md](docs/mcs/README.md).

### Teste de software

| Pedido | Onde está |
|---|---|
| Testes unitários | Pastas [`util`](backend/src/test/java/com/nexsite/backend/util), [`service`](backend/src/test/java/com/nexsite/backend/service), [`repository`](backend/src/test/java/com/nexsite/backend/repository), [`config`](backend/src/test/java/com/nexsite/backend/config) e [`exception`](backend/src/test/java/com/nexsite/backend/exception): regras testadas sem banco |
| Testes de integração | Pasta [`integracao`](backend/src/test/java/com/nexsite/backend/integracao): Spring com o PostgreSQL de verdade |
| Teste de sistema (fim a fim) | [`FluxoCompletoSistemaTest`](backend/src/test/java/com/nexsite/backend/sistema/FluxoCompletoSistemaTest.java): o fluxo completo de uso em 17 etapas, do cadastro da empresa até a moderação pelo admin |
| Como rodar e onde ver o resultado | Seção [Testes](#4-testes) deste README. São 325 testes, que rodam sozinhos no GitHub a cada envio ([aba *Actions*](https://github.com/GustavoFDoutor/NexSite/actions)) |

### Gerenciamento de banco de dados

| Pedido | Onde está |
|---|---|
| Qual plataforma | [1.1 Plataforma](docs/ARQUITETURA.md#11-plataforma) |
| Multi-tenant ou single-tenant | [1.2 Single-tenant ou multi-tenant?](docs/ARQUITETURA.md#12-single-tenant-ou-multi-tenant) |
| Modelagem | [1.3 Modelagem](docs/ARQUITETURA.md#13-modelagem) |
| Arquitetura | [1.4 Arquitetura de acesso ao banco](docs/ARQUITETURA.md#14-arquitetura-de-acesso-ao-banco) |
| Infraestrutura | [1.5 Infraestrutura do banco](docs/ARQUITETURA.md#15-infraestrutura-do-banco) |
| Backup | [1.6 Backup e restauração](docs/ARQUITETURA.md#16-backup-e-restauração) e o script [`scripts/backup-banco.ps1`](scripts/backup-banco.ps1) |
| Segurança | [1.7 Segurança dos dados](docs/ARQUITETURA.md#17-segurança-dos-dados) |

### Desenvolvimento de sistemas distribuídos

| Pedido | Onde está |
|---|---|
| A aplicação | [2.1 A aplicação](docs/ARQUITETURA.md#21-a-aplicação) |
| Arquitetura e camadas | [2.2 Arquitetura e camadas](docs/ARQUITETURA.md#22-arquitetura-e-camadas) |
| Componentes | [2.3 Componentes](docs/ARQUITETURA.md#23-componentes) |
| Serviços e integrações | [2.4 Serviços e integrações](docs/ARQUITETURA.md#24-serviços-e-integrações) |
| Protocolos | [2.5 Protocolos](docs/ARQUITETURA.md#25-protocolos) |
| Provisionamento | [2.6 Provisionamento](docs/ARQUITETURA.md#26-provisionamento) |
| Orquestração | [2.7 Orquestração](docs/ARQUITETURA.md#27-orquestração) |
| Observabilidade | [2.8 Observabilidade](docs/ARQUITETURA.md#28-observabilidade) |
| Segurança | [2.9 Segurança](docs/ARQUITETURA.md#29-segurança) |

Os testes que comprovam essas duas partes estão em [Testes que comprovam o que está aqui](docs/ARQUITETURA.md#testes-que-comprovam-o-que-está-aqui).

## O que já funciona

**Para quem procura empresas**
- Busca por nome e descrição (sem diferenciar acentos: "programacao" acha "programação"), com filtros por categoria, tipo (prestadora de serviços, loja ou site), estado, cidade (lista do IBGE), faixa de preço e nota mínima
- Página inicial com as categorias ordenadas pela quantidade de empresas, as 5 empresas mais bem avaliadas em destaque e as 4 cadastradas mais recentemente. Os 3 cartões ao lado da busca, no topo, são sorteados a cada visita entre as 24 mais recentes que não aparecem nessas seções, de categorias diferentes quando dá; com poucas empresas, aparecem menos cartões em vez de repetir
- Ordenação: mais recentes, **mais bem avaliadas** (a nota leva em conta a quantidade de avaliações), nome e preço
- Perfil completo de cada empresa
- Avaliações de 1 a 5 estrelas (só números inteiros: 4.5 é recusado) com comentário opcional de até 1000 caracteres (5 por vez, com "mostrar mais")
- Favoritos e filtro "só os meus favoritos", combinável com os outros filtros
- **Denunciar uma avaliação** (link "Denunciar" embaixo dela no perfil): qualquer pessoa ou empresa logada pode, inclusive a empresa avaliada, menos o próprio autor; uma denúncia por conta em cada avaliação. Motivos: Ofensiva, Spam ou propaganda, Falsa ou enganosa, Outro, com detalhe opcional (até 300 caracteres). A avaliação continua no site até o administrador decidir
- **Denunciar uma empresa** (link "Denunciar empresa" no quadro de contato do perfil): motivos Foto ou logo impróprio, Nome impróprio, Categoria ou tipo errado, Informações falsas ou enganosas, Golpe ou fraude e Outro, com detalhe opcional. Cada conta tem no máximo uma denúncia pendente por empresa; depois que o admin decide, pode denunciar de novo. A empresa não denuncia a si mesma
- **Galeria de fotos** no perfil (clique para ampliar; setas do teclado passam as fotos)

**Para empresas**
- Cadastro com CNPJ (numérico ou alfanumérico, com dígitos verificadores), até 3 categorias, tipo, local, preço, site, telefone e descrição
- A cidade é conferida no back-end com a lista oficial de municípios do IBGE (`backend/src/main/resources/municipios-ibge.csv`) e gravada com o nome oficial
- **Edição dos próprios dados** na página "Minha empresa" (o CNPJ não pode ser alterado)
- **Planos** (bloco "Plano do anúncio" na Minha empresa): toda empresa nova começa no **Gratuito** por 30 dias (`PLANO_GRATIS_DIAS`); depois o anúncio sai do site até ela escolher **Normal** ou **Patrocinado**. A patrocinada aparece no topo da busca (menos em "Mais bem avaliadas", que continua só pela nota) e nos destaques da home, com o selo "Patrocinado". Ainda não há cobrança
- **Logo e fotos** (bloco "Logo e fotos" na Minha empresa): um logo, que aparece nos cartões e no perfil (sem logo, aparece a inicial do nome), e até 6 fotos na galeria do perfil. Só JPEG ou PNG de até 2 MB e até 8000 x 8000 pixels. O servidor confere o tipo pelo conteúdo do arquivo (não pelo nome), aplica a rotação do celular e regrava a imagem (logo até 400 px, fotos até 1600 px), o que tira os dados de localização e qualquer coisa escondida no arquivo. As imagens ficam no banco (tabela `fotos_empresa`)
- **Desempenho** (página `desempenho.html`, só para a conta da empresa: aba "Desempenho" na barra do celular e link no cabeçalho do computador): visitas ao perfil e cliques em WhatsApp, Ligar e site nos últimos 7 ou 30 dias, com a variação em relação ao período anterior, os cliques por visita (cliques ÷ visitas, em média e sem porcentagem, porque a mesma pessoa pode clicar mais de uma vez) e um gráfico de visitas por dia. O perfil avisa o servidor quando abre e quando alguém clica num contato (`registrarEvento`, com `keepalive`). Para o número ser justo, cada IP conta uma vez por dia em cada item, e a própria empresa e o admin não contam. No banco fica só a soma de cada dia (tabela `metricas_empresa`, uma linha por empresa e dia, somada com `insert ... on conflict`); a lista de IPs do dia fica só na memória e some na virada do dia (ou se o servidor reiniciar). O "dia" é o de Brasília. Sem nenhuma visita no período, a página mostra só um aviso, sem o gráfico em branco
- **Minha conta** (conta.html) para pessoas: dados, até 6 favoritas (com o ♥ funcionando) e as próprias avaliações, com "Mostrar mais"

**Conta**
- Cadastro de pessoa exige nome e sobrenome, só com letras (o nome de empresa é livre). Nome digitado todo em minúsculas ganha as iniciais maiúsculas ("carla da silva" vira "Carla da Silva"); com alguma maiúscula, fica como a pessoa escreveu
- Cadastro e login reais (senha com BCrypt), limite de tentativas de login, sessão por token (30 dias) e logout
- **Login e cadastro sem janelas de alerta**: o erro aparece dentro do formulário e o campo com problema fica em vermelho (ex.: e-mail já em uso, CNPJ repetido, senhas diferentes). O botão vira "Entrando…" ou "Criando conta…" e trava até a resposta, e se o servidor demorar mais de 6 segundos (hospedagem gratuita "acordando") aparece um aviso para aguardar
- **Depois de criar a conta, já entra nela**: a empresa vai para "Minha empresa" (para colocar logo e fotos) e a pessoa volta para onde estava (ex.: o perfil que queria favoritar, pelo `retorno`, que passa do login para o cadastro e vice-versa)
- **Trocar e-mail e senha** (pessoa em "Minha conta", empresa em "Minha empresa"): pede a senha atual, que conta no mesmo limite de tentativas do login; trocar a senha encerra as sessões dos outros aparelhos. O admin só troca a senha (aba "Minha conta" do painel): o e-mail dele vem do `ADMIN_EMAIL` e a API recusa a troca (403), porque com outro e-mail o servidor criaria um segundo admin na próxima vez que ligasse
- **Inativar a conta** (no mesmo bloco, com a senha atual): nada é apagado e todas as sessões acabam. A empresa de uma conta inativa some da busca, da home, do ranking e do perfil; as avaliações de uma pessoa inativa continuam publicadas. Entrar de novo reativa a conta

**Administrador** (admin.html; o nome no cabeçalho leva para lá)
- A conta de administrador é criada quando o back-end inicia, a partir de `ADMIN_EMAIL` e `ADMIN_SENHA` (no `.env`). Ninguém se cadastra como admin pelo site, e a conta de admin não pode ser inativada nem suspensa. Se o e-mail já tiver conta, nada muda (a senha do `.env` não sobrescreve a do banco; troque na aba "Minha conta" do painel). Para mudar o e-mail do admin, ele tem que ser trocado no banco e no `ADMIN_EMAIL` ao mesmo tempo
- **Resumo**: empresas por plano, empresas no site, gratuitos acabando nos próximos 7 dias e já vencidos, pessoas, contas suspensas, avaliações (e quantas ocultas) e denúncias pendentes
- **Denúncias**, em duas partes:
  - *Empresas denunciadas*: os motivos, quem denunciou, o logo e as fotos. O admin pode **remover** uma foto ou o logo, **suspender** a conta (o que encerra as denúncias) ou **encerrar** as denúncias sem mudar nada. Nome e categoria o admin não edita: só a própria empresa
  - *Avaliações denunciadas*: com quantas denúncias, os motivos e quem denunciou. **Ocultar** tira a avaliação do perfil, da média e do ranking; **Manter** deixa como está; as duas encerram as denúncias
- **Empresas**: busca por nome, e-mail ou CNPJ; trocar o plano (no Gratuito, os dias somam ao prazo que ainda resta); encerrar o grátis na hora (o anúncio sai do site até a empresa escolher Normal ou Patrocinado, como quando o prazo acaba sozinho); ver e remover o logo e as fotos; suspender ou reativar a conta
- **Pessoas**: busca por nome ou e-mail; suspender ou reativar a conta
- **Avaliações**: as mais recentes (ou só as ocultas), com ocultar e mostrar de novo
- Só as fotos que o admin remove são apagadas de vez; o resto pode ser desfeito: avaliação oculta pode voltar e conta suspensa pode ser reativada. **Suspensa** é diferente de inativa: a conta sai do site e o login é recusado até o admin reativar (entrar de novo não reativa). O autor de uma avaliação oculta ainda a vê em "Minha conta", com um aviso
- Cada ação do admin fica registrada no log do servidor, com o e-mail do admin

## Estrutura

```
frontend/              → site (HTML/CSS/JS puro)
  *.html               → index, busca, filtros, perfil, cadastro, login, editar-empresa, desempenho, conta, admin,
                         termos, privacidade e 404 (página "não encontrada" do site publicado)
  css/base.css         → o que todas as páginas usam: cores, fontes, cabeçalho, botões,
                         barra de busca, cartões de empresa, formulários, mensagens e a mini tela
                         de confirmação (função confirmar() do nucleo.js, no lugar do confirm() do navegador)
  css/<página>.css     → só o que é daquela página (ex.: css/perfil.css)
  img/                 → ícones do site: favicon.svg (o principal), favicon.png (32 px, para
                         navegadores sem SVG) e apple-touch-icon.png (180 px, tela inicial do celular)
  js/config.js         → endereço da API (o único arquivo que muda ao publicar o site)
  js/nucleo.js         → o que todas as páginas usam: conversa com a API, auxiliares, sessão e cabeçalho,
                         barra do celular, favoritos, cartões de empresa, confirmar() e o início de cada página
  js/inicio.js         → página inicial (index)
  js/busca.js          → busca, filtros na URL e tela de filtros do celular (busca e filtros)
  js/perfil.js         → perfil da empresa, avaliações e denúncias
  js/campos-empresa.js → campos da empresa, iguais no cadastro e na edição
  js/entrar.js         → login e cadastro (envio, erros no formulário, "Lembrar de mim")
  js/seguranca-conta.js → trocar e-mail e senha, inativar a conta (conta, editar-empresa e admin)
  js/editar-empresa.js → Minha empresa: dados do anúncio, logo e fotos
  js/desempenho.js     → painel de desempenho da empresa
  js/conta.js          → Minha conta da pessoa
  js/admin.js          → área do administrador
  js/cadastro.js       → troca de passos e máscara de CNPJ do cadastro
  _headers             → instruções de segurança que o Cloudflare envia com as páginas (ex.: nenhum
                         outro site pode mostrar o NexSite dentro de uma moldura)
backend/               → API (Spring Boot + PostgreSQL) e os testes (backend/src/test)
docs/ARQUITETURA.md    → arquitetura, banco de dados (modelagem com diagrama, backup, segurança) e
                         infraestrutura (camadas, protocolos, provisionamento, orquestração, observabilidade)
docs/ihc/              → Interação Humano-Computador: usuários e personas, tarefas e diálogo, protótipos
                         (baixa, média e alta fidelidade), heurísticas de Nielsen e acessibilidade
docs/mcs/              → Gerência de Configuração e Mudanças: itens de configuração, versões e branches,
                         pedidos de mudança (CR) com o CCB, qualidade, auditoria e testes de regressão
.github/               → modelos de pull request e de pedido de mudança
scripts/               → backup-banco.ps1 e restaurar-banco.ps1 (cópia do banco com o pg_dump)
```

**Ordem dos scripts:** toda página carrega `js/config.js`, depois `js/nucleo.js` e só então o(s) arquivo(s) dela (ex.: `perfil.html` carrega `perfil.js`; `editar-empresa.html` carrega `campos-empresa.js`, `seguranca-conta.js` e `editar-empresa.js`). São `<script>` comuns, sem `import`, para o site funcionar também aberto direto do disco. O início (no fim do `nucleo.js`) só chama as funções `iniciar...` que existem na página. Uma função nova usada por mais de uma página vai para o `nucleo.js`.

Para a visão de arquitetura e infraestrutura (com os diagramas), veja **[docs/ARQUITETURA.md](docs/ARQUITETURA.md)**. Para a parte de usabilidade e acessibilidade, veja **[docs/ihc/](docs/ihc/README.md)**. Para o controle de versões e de mudanças (como uma mudança é pedida, aprovada, feita e auditada), veja **[docs/mcs/](docs/mcs/README.md)**.

Cada página carrega `css/base.css` e depois o seu próprio CSS, que pode ajustar algo do base (por isso a ordem dos `<link>` importa). Nenhum HTML tem `<style>`, `style="..."` ou `onclick` (a única exceção são as alturas das barrinhas do gráfico ilustrativo da home).

Todas as páginas têm o mesmo ícone e a cor da barra do navegador no celular (`theme-color`). As páginas públicas (início, busca, perfil, cadastro, login, termos e privacidade) têm `<meta name="description">`, o texto que aparece no Google e nas prévias de link; no perfil, o JS troca esse texto pelo começo da descrição da empresa. As páginas pessoais ou de apoio (conta, editar-empresa, filtros e admin) têm `noindex`, para não aparecerem em buscadores. Os títulos seguem o padrão "Página | NexSite".

**Celular** (telas de até 700 px): o site vira um "aplicativo". O cabeçalho fica numa linha só (marca e conta) e aparece uma **barra de navegação fixa no pé da tela**, montada pelo `nucleo.js` (`montarNavegacaoApp`, chamada pelo `renderizarCabecalho`): Início e Buscar, e depois Entrar (sem login), Favoritas e Conta (pessoa), Minha página, Desempenho e Editar (empresa; no computador, Desempenho e Editar viram links no cabeçalho) ou Painel (admin), com a página atual destacada. Os ícones são SVG criados com `createElementNS`. Login, cadastro e filtros não têm a barra (são telas de tela cheia). Na home, categorias, destaques e novidades viram **faixas que correm para o lado** (classe `faixa-lateral`, que no computador não faz nada); na busca, o campo de busca aparece no topo e "Filtrar" e "Ordenar" ficam lado a lado; os cartões ficam compactos e o cartão inteiro abre o perfil. No perfil, os contatos (Site, WhatsApp, Ligar) e o coração ficam numa **barra fixa** logo acima da navegação (só aparece se a empresa tiver site ou telefone), e as fotos correm para o lado. O rodapé da home vira um rodapé simples (marca, "Termos de uso · Privacidade" e "© 2026 NexSite · Goiânia, Brasil"): as colunas de links somem, porque esses destinos já estão no topo, na barra de baixo e na própria home. Os campos usam letra de 16 px, para o iPhone não dar zoom. Acima de 700 px, nada disso aparece e o layout é o de sempre.

**Termos de uso e Política de privacidade** (`termos.html` e `privacidade.html`): descrevem o que o sistema faz de verdade (dados guardados, o que é público, moderação, planos, terceiros como Google Fonts e IBGE) e o contato `nexsiteofc@gmail.com`. Os links ficam no rodapé de todas as páginas públicas e no texto de aceite do cadastro (abrem em outra aba, para não perder o formulário). Se o sistema mudar o que guarda ou mostra, atualize as duas páginas e a data "Atualizado em". Antes de ir ao ar de verdade, vale a revisão de um advogado.

O front fica numa pasta própria de propósito: o servidor do site (Live Server, por exemplo) só entrega o que está dentro da pasta servida. Se o site fosse servido da raiz do projeto, qualquer um conseguiria baixar `backend/.env`, que tem a senha do banco.

## Como rodar

### 1. Banco de dados
Crie um banco PostgreSQL chamado `nexsite_db`. As tabelas são criadas sozinhas na primeira execução.

### 2. Back-end
Requer **Java** e **Maven** (ou a sua IDE).

```bash
cd backend
mvn spring-boot:run
```

Antes da primeira execução, crie na pasta `backend` (junto do `pom.xml`) um arquivo chamado `.env` com a senha do seu PostgreSQL:

```
DB_PASSWORD=sua-senha-aqui
```

O `.env` fica fora do GitHub (está no `.gitignore`). Se quiser, pode incluir também `DB_URL` e `DB_USER` (veja a tabela abaixo).

A API sobe em `http://localhost:8080`. Se aparecer `Could not resolve placeholder 'DB_PASSWORD'`, o `.env` não foi encontrado: ele precisa estar na pasta de onde você roda o comando (`backend`). Também funciona definir `DB_PASSWORD` como variável de ambiente.

| Variável | Padrão | Para quê |
|---|---|---|
| `DB_URL` | `jdbc:postgresql://localhost:5432/nexsite_db` | endereço do banco |
| `DB_USER` | `postgres` | usuário do banco |
| `DB_PASSWORD` | *(obrigatória)* | senha do banco |
| `DDL_AUTO` | `update` | como o Hibernate cuida das tabelas |
| `SHOW_SQL` | `false` | mostra o SQL no console |
| `PLANO_GRATIS_DIAS` | `30` | quantos dias dura o plano gratuito de uma empresa nova |
| `ADMIN_EMAIL`, `ADMIN_SENHA` | *(vazias: sem admin)* | conta de administrador criada ao iniciar (senha de 8 a 72 caracteres). Coloque no `.env`, nunca num arquivo versionado |
| `CORS_ORIGENS` | `localhost:5500`, `127.0.0.1:5500`, `localhost:3000`, `localhost:8081` e `null` | quais endereços de site podem chamar a API |
| `PORT` | `8080` | porta da API. Serviços de hospedagem (Render, Railway...) costumam definir sozinhos |
| `FORWARD_HEADERS` | `none` | use `native` quando a API estiver atrás de um proxy de confiança (o normal em hospedagem): assim o limite de tentativas de login vê o IP de cada pessoa, e não o do proxy. Com `none` atrás de proxy, 20 senhas erradas de qualquer pessoa bloqueiam o login de todos por 15 minutos. Não use `native` com a API exposta direto, porque aí o IP poderia ser forjado |

#### Publicar (deploy)
- **Banco:** use um banco próprio (nunca o `nexsite_test`, que os testes apagam) e defina `DB_URL`, `DB_USER` e `DB_PASSWORD` nas variáveis de ambiente do serviço. Depois que as tabelas existirem, `DDL_AUTO=validate` é o mais seguro.
- **Admin:** defina `ADMIN_EMAIL` e `ADMIN_SENHA` (uma senha forte) nas variáveis de ambiente. Depois do primeiro início, a senha pode ser trocada no painel.
- **Proxy e porta:** `FORWARD_HEADERS=native` atrás do proxy do serviço. `PORT` normalmente já vem definida.
- **CORS:** `CORS_ORIGENS` com o endereço exato do site publicado, ex.: `https://nexsite.com.br` (sem `null` e sem os endereços de `localhost`).
- **Front:** preencha `apiUrl` em `frontend/js/config.js` com o endereço da API publicada, terminando em `/api`. Com site e API em endereços diferentes, o automático não funciona. Se o site for `https`, a API também precisa ser, senão o navegador bloqueia as chamadas.
- **Publique só a pasta `frontend`** como site.

##### Passo a passo usado no NexSite (Neon + Render + Cloudflare)
1. **Banco no [Neon](https://neon.tech)**: crie um projeto na região *AWS US East (N. Virginia)*. Em "Connect", desligue o *connection pooling* (o Hibernate funciona melhor com a conexão direta). O Neon mostra um endereço assim: `postgresql://USUARIO:SENHA@HOST/BANCO?sslmode=require`. Ele vira três variáveis:
   - `DB_URL=jdbc:postgresql://HOST/BANCO?sslmode=require`
   - `DB_USER=USUARIO`
   - `DB_PASSWORD=SENHA`
2. **API no [Render](https://render.com)**: *New → Web Service*, escolha o repositório, *Root Directory* `backend`, *Language* `Docker`, região *Virginia (US East)*. O `backend/Dockerfile` compila e roda a API (sem os testes, que precisam do banco de teste local). Em *Environment*, defina:
   - `DB_URL`, `DB_USER`, `DB_PASSWORD` (do passo 1)
   - `DDL_AUTO=update` no primeiro início (cria as tabelas); depois troque para `validate`
   - `FORWARD_HEADERS=native`
   - `ADMIN_EMAIL` e `ADMIN_SENHA` (senha forte; depois do primeiro início ela pode ser trocada no painel, e o valor da variável não sobrescreve a troca)
   - `CORS_ORIGENS=https://nexsite.SEU-USUARIO.workers.dev` (o endereço do passo 3)
   - *Health Check Path*: `/actuator/health` (responde `{"status":"UP"}` só quando a API está no ar e consegue falar com o banco; nenhum outro endpoint do Actuator fica aberto)

   No plano grátis a API "dorme" depois de uns 15 minutos sem uso, e a primeira visita seguinte espera cerca de 1 minuto. Nessa espera o site publicado mostra o aviso "O servidor está ligando…", e se a API não responder, o visitante vê uma mensagem simples, sem o endereço da API (no PC, a mensagem continua técnica, para ajudar a achar o problema).
3. **Site no [Cloudflare](https://dash.cloudflare.com)** (Workers com arquivos estáticos): *Workers & Pages → Create → Import a repository*, escolha o repositório, *Deploy command* `npx wrangler deploy`. O `wrangler.jsonc` (na raiz do projeto) diz para publicar só a pasta `frontend` e mostrar a `frontend/404.html` em endereços que não existem. O `frontend/_headers` acrescenta proteções às páginas (bloqueio de moldura e outras duas). O site fica em `https://nexsite.SEU-USUARIO.workers.dev`, e os endereços aparecem sem o `.html` (`/perfil?id=1`).
4. Em `frontend/js/config.js`, coloque o endereço da API em `API_PUBLICADA` (no NexSite, `https://nexsite-api.onrender.com/api`) e envie para o GitHub: o Cloudflare publica de novo sozinho. O arquivo escolhe sozinho: aberto no PC ou na rede de casa, o site usa a API do próprio PC (os testes não vão para o banco de verdade); publicado, usa a do Render. O Render também publica de novo a cada envio que mude o `backend`.

### 3. Front-end
Abra `frontend/index.html` pelo navegador ou, melhor, sirva **só a pasta `frontend`** (no VS Code: abra a pasta `frontend` e use o Live Server, porta 5500). Nunca sirva a raiz do projeto, senão o `backend/.env` fica acessível pelo navegador.

**Endereço da API** (`frontend/js/config.js`, carregado antes do `nucleo.js` em todas as páginas):

```js
window.NEXSITE_CONFIG = { apiUrl: '' };
```

- `apiUrl: ''` (o padrão) é **automático**: a API fica no mesmo computador que serve o site, na porta 8080. Site em `http://localhost:5500` → API em `http://localhost:8080/api`; site em `http://192.168.0.10:5500` (pelo celular, na mesma rede) → `http://192.168.0.10:8080/api`; HTML aberto direto do disco (`file://`) → `http://localhost:8080/api`.
- Para publicar com a API em outro endereço, preencha o endereço completo, terminando em `/api`, ex.: `apiUrl: 'https://api.nexsite.com.br/api'`. Só vale `http://` ou `https://`; um valor inválido gera um aviso no console e o site usa o automático.
- O endereço só pode vir desse arquivo, nunca da URL da página nem do armazenamento do navegador: senão um link malicioso poderia mandar o token de login para outro servidor.

Se você servir o site por outro endereço ou porta (inclusive o IP da rede, para abrir pelo celular), inclua-o em `CORS_ORIGENS`, ex.: `CORS_ORIGENS=http://localhost:5500,http://192.168.0.10:5500`. O valor `null` é o que o navegador envia quando o HTML é aberto direto do disco (`file://`); retire-o em produção.

### 4. Testes
Os testes usam um banco separado, `nexsite_test` (crie uma vez: `CREATE DATABASE nexsite_test;`). As tabelas são recriadas a cada execução; o `nexsite_db` nunca é tocado.

```bash
cd backend
mvn test
```

São três camadas: unitários (regras, sem banco), integração (Spring + PostgreSQL) e sistema (o back-end inteiro respondendo pedidos HTTP de verdade, num fluxo completo de uso). Cada camada também roda sozinha (dentro de `backend`):

```bash
mvn test "-Dtest=!**/integracao/**, !**/sistema/**"   # só os unitários (pastas util, service, repository...)
mvn test "-Dtest=**/integracao/**"                    # só os de integração
mvn test "-Dtest=**/sistema/**"                       # só o de sistema
```

O teste de sistema (`sistema/FluxoCompletoSistemaTest`) é um roteiro só, mostrado no relatório em 17 etapas com nome: do site vazio e do cadastro da empresa até a busca, favoritos, avaliações, ranking, logout, troca de senha, inativação, plano Patrocinado, denúncias tratadas pelo admin e bloqueio de login. As etapas rodam em ordem; se uma falha, as seguintes aparecem como puladas. O resultado de cada classe fica em `backend/target/surefire-reports`.

**No GitHub, os testes rodam sozinhos** (`.github/workflows/testes.yml`): a cada envio de commits, em qualquer branch, o GitHub Actions sobe um PostgreSQL temporário, cria o `nexsite_test` e roda `mvn test`. O resultado aparece como o check "Testes de regressão" no pull request, e o relatório fica guardado por 30 dias na aba *Actions* (arquivo `relatorio-testes`). O banco temporário aceita conexão sem senha e só existe durante o teste, então nenhuma senha vai para o repositório.

## API (resumo)

| Método e rota | Descrição |
|---|---|
| `POST /api/auth/cadastro`, `POST /api/auth/login`, `POST /api/auth/logout` | conta e sessão |
| `GET /api/empresas` | lista com filtros (`q`, `categorias`, `tipos`, `estado`, `cidade`, `precoMin`, `precoMax`, `notaMin`, `favoritas`, `ordem`, `pagina`, `tamanho`) |
| `GET /api/empresas/{id}` | perfil público |
| `GET` / `PUT /api/empresas/minha` | a empresa da conta logada (ler e editar) |
| `GET /api/empresas/opcoes`, `GET /api/empresas/resumo` | listas de filtros e números da home |
| `GET /api/empresas/{id}/avaliacoes`, `GET` / `PUT` / `DELETE .../avaliacoes/minha` | avaliações |
| `GET /api/avaliacoes/minhas` | avaliações da pessoa logada (paginado, máx. 20; 401 sem login, 403 para empresa) |
| `PUT /api/empresas/minha/plano` | trocar o plano da empresa logada (`{"plano": "NORMAL"}` ou `"PATROCINADO"`; o gratuito só vale no começo) |
| `PUT /api/conta/email`, `PUT /api/conta/senha`, `PUT /api/conta/inativar` | trocar e-mail ou senha, ou inativar a conta logada (pedem `senhaAtual`; o admin não troca o e-mail: 403; trocar a senha encerra as outras sessões, inativar encerra todas; o login reativa e responde `"reativada": true`) |
| `PUT /api/conta/nome` | a pessoa corrige o próprio nome (CR-20; `{"nome": "Ana Souza"}`; mesmas regras do cadastro; devolve `{"nome": ...}`; 403 para empresa e admin) |
| `GET /api/favoritos`, `PUT` / `DELETE /api/favoritos/{empresaId}` | favoritos |
| `POST /api/avaliacoes/{id}/denuncias` | denunciar uma avaliação (`{"motivo": "OFENSIVA", "detalhe": "..."}`; 204; o próprio autor e o admin não podem; repetir dá 400) |
| `GET /api/empresas/{id}/avaliacoes/denunciadas-por-mim` | ids das avaliações da empresa que a conta logada já denunciou (CR-19; o perfil mostra "Denunciada"; 401 sem login; lista vazia para o admin) |
| `POST /api/empresas/{id}/denuncias` | denunciar uma empresa (`{"motivo": "FOTO", "detalhe": "..."}`; 204; a própria empresa e o admin não podem; outra enquanto a anterior está pendente dá 400) |
| `GET /api/fotos/{id}` | a imagem (logo ou foto) de uma empresa que está no site |
| `GET /api/empresas/minha/fotos` | logo e fotos da empresa logada (`{"logoId", "fotos", "maxFotos"}`) |
| `PUT` / `DELETE /api/empresas/minha/logo` | enviar (ou trocar) e remover o logo |
| `POST /api/empresas/minha/fotos`, `DELETE /api/empresas/minha/fotos/{fotoId}` | adicionar (até 6) e remover fotos da galeria |
| `POST /api/empresas/{id}/eventos` | conta uma visita ou um clique (`{"tipo": "VISITA"}`, `"SITE"`, `"WHATSAPP"` ou `"LIGAR"`); login opcional, sempre 204 (404 se a empresa não está no site) |
| `GET /api/empresas/minha/desempenho?dias=30` | desempenho da empresa logada nos últimos 7 ou 30 dias e no período anterior, com as visitas e cliques de cada dia |
| `GET /api/admin/resumo`, `GET /api/admin/denuncias` | números do painel e avaliações com denúncia pendente |
| `GET /api/admin/denuncias-empresas`, `PUT /api/admin/empresas/{id}/denuncias/encerrar` | empresas com denúncia pendente (com logo e fotos); encerrar as denúncias sem mudar nada |
| `DELETE /api/admin/fotos/{fotoId}` | remover um logo ou uma foto imprópria (204) |
| `GET /api/admin/empresas?q=`, `PUT /api/admin/empresas/{id}/plano`, `PUT /api/admin/empresas/{id}/encerrar-gratis` | buscar empresas, trocar o plano (`{"plano": "GRATUITO", "diasGratis": 15}`) e encerrar o grátis agora (400 se a empresa não está no grátis) |
| `GET /api/admin/pessoas?q=`, `PUT /api/admin/contas/{usuarioId}/suspensa` | buscar pessoas; suspender ou reativar uma conta (`{"suspensa": true}`) |
| `GET /api/admin/avaliacoes?ocultas=`, `PUT /api/admin/avaliacoes/{id}/oculta` | avaliações (inclusive ocultas); ocultar ou mostrar de novo (`{"oculta": true}`), o que também encerra as denúncias |

As rotas `/api/admin/**` respondem 401 sem login e 403 para quem não é administrador. As listas do admin vêm de 20 em 20 (`pagina`).

O envio de imagem é `multipart/form-data` com o arquivo no campo `arquivo`. Acima de 2 MB a API responde 413 (`spring.servlet.multipart.max-file-size=2MB`, pedido inteiro até 3 MB); tipo errado ou arquivo que não abre dá 400. A imagem volta com `X-Content-Type-Options: nosniff`, uma CSP que não deixa rodar nada e cache de 1 hora (trocar o logo gera outro id, então a imagem nova aparece na hora).

Rotas que mudam algo ou mostram dados da conta exigem `Authorization: Bearer <token>`. Todo erro, inclusive os inesperados, volta no formato `{"erro": "mensagem"}`; o detalhe técnico fica só no log do servidor.

**Saúde e logs:** `GET /actuator/health` responde `{"status":"UP"}` (ou 503 se o banco cair), sem detalhes; é o que o Render usa no Health Check. Cada pedido à API gera uma linha no log, como `GET /api/empresas 200 35ms` (`config/LogRequisicoes`), sem o que vem depois do `?`, sem o corpo e sem o token; acima de 2 segundos, a linha sai como aviso, com "(lento)".

## Backup do banco
Na pasta do projeto (o `pg_dump` vem com o PostgreSQL; a senha vem do `backend\.env`, de variável de ambiente, ou é perguntada sem aparecer na tela):

```powershell
powershell -ExecutionPolicy Bypass -File scripts\backup-banco.ps1
powershell -ExecutionPolicy Bypass -File scripts\backup-banco.ps1 -Url "jdbc:postgresql://HOST/neondb?sslmode=require" -Usuario USUARIO
powershell -ExecutionPolicy Bypass -File scripts\restaurar-banco.ps1 -Arquivo backups\ARQUIVO.dump -Destino nexsite_restaurado
```

O primeiro faz o backup do banco do PC; o segundo, do banco publicado (Neon: `HOST` e `USUARIO` ficam em *Connect* no painel). Os arquivos vão para `backups/` (fora do Git, porque têm dados das contas), e ficam os 10 mais novos. O terceiro confere um backup: restaura num banco novo do PC e mostra quantas linhas tem cada tabela. Ele não restaura no banco publicado (para isso há o *Restore* do Neon), recusa o `nexsite_test` e pede confirmação antes de sobrescrever o `nexsite_db`. Detalhes em [docs/ARQUITETURA.md](docs/ARQUITETURA.md#16-backup-e-restauração).

## Ainda não existe
- Verificação de e-mail no cadastro e consulta real do CNPJ na Receita
- Cobrança dos planos (hoje a empresa troca de plano sem pagar)
- Exclusão definitiva da conta e cópia dos dados pelo próprio site (hoje o pedido é feito por e-mail, como diz a Política de privacidade)

## Autores

**Filipi Vieira Giaconete** · **João Victor Gonçalves** · **Gustavo Fernandes** · **Samuel da Silva**
