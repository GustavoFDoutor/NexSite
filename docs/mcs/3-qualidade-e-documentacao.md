# 3. Qualidade de código, modularização e documentação técnica

Como o código do NexSite é organizado para que uma mudança atinja o menor número possível de itens de configuração, e onde está a documentação que permite avaliar o impacto de cada pedido.

## 3.1 Modularização da API (back-end)

A API segue camadas, e cada camada só conversa com a de baixo:

```mermaid
flowchart LR
    C["controller (10)<br/>recebe o pedido HTTP"] --> S["service (15)<br/>regras de negócio"]
    S --> R["repository (10)<br/>acesso ao banco"]
    R --> M["model (17)<br/>tabelas"]
    C -. "dto (27)" .- S
    S -. "util (6)" .- U["CNPJ, nomes, imagens,<br/>municípios, ranking"]
    X["exception (7)<br/>erros com mensagem padrão"] -.- C
    K["config (5)<br/>CORS, senha, relógio, log, admin"] -.- C
```

*(entre parênteses: quantidade de classes em cada pacote de `backend/src/main/java/com/nexsite/backend`)*

| Decisão | Por que ajuda a gerência de configuração |
|---|---|
| **Controller não tem regra de negócio**, só chama o service | Uma mudança de regra fica num arquivo só, e os testes de service a cobrem |
| **DTOs separados das tabelas** (`dto/`) | Mudar o banco não muda o formato da API que o site usa, e vice-versa |
| **Validação do anúncio num lugar só** (`EmpresaDados`), igual no cadastro e na edição | Um pedido de mudança sobre um campo da empresa mexe em um arquivo, não em dois |
| **Fórmula do ranking em dois lugares, com teste de igualdade** (`RankingNotas` em Java e `EmpresaSpecs.ordenarPorNota` em SQL; `RankingParidadeTest`) | Se alguém mudar uma e esquecer a outra, o teste falha |
| **Erros tratados num lugar só** (`GlobalExceptionHandler`) | Toda resposta de erro tem o mesmo formato |
| **Configuração fora do código** (`application.properties` + variáveis de ambiente) | A mesma versão roda no PC, nos testes e no Render; senhas nunca entram no Git |
| **Relógio injetável** (`ClockConfig`) | Testes de plano grátis e de limite de login não dependem da hora real |

## 3.2 Modularização do site (front-end)

| Decisão | Por que ajuda |
|---|---|
| **Um CSS e um JS por página**, mais `base.css` e `nucleo.js` compartilhados | O pedido de mudança aponta exatamente os arquivos afetados (veja a coluna "ICs afetados" da [parte 2](2-pedidos-de-mudanca.md)) |
| **`config.js` é o único arquivo que muda ao publicar** | O endereço da API é um item de configuração isolado (IC-04) |
| **Início automático**: o `nucleo.js` só chama as funções `iniciar...` que existem na página | Uma página nova não exige mudar as outras |
| **Dados da API sempre com `textContent`**, nunca `innerHTML` | Evita injeção de código (XSS); regra verificada na auditoria (parte 4, item Q3) |
| **Sem `style=""`, `<style>` ou `onclick` no HTML** | Aparência só no CSS e comportamento só no JS: cada mudança tem um lugar certo |

Tamanho atual: 13 páginas, 13 arquivos CSS e 13 arquivos JS (cerca de 4.100 linhas de JS).

## 3.3 Testes automáticos

Os testes ficam em `backend/src/test` (IC-09) e rodam com `mvn test`, num banco separado (`nexsite_test`) com trava de segurança: se o nome do banco não terminar em `_test`, o teste para antes de apagar qualquer coisa.

| Camada | Pastas | O que garante |
|---|---|---|
| Unitários | `util/`, `service/`, `repository/`, `config/`, `exception/` | Regras isoladas: CNPJ, nomes, ranking, login, sessões, validação do anúncio |
| Integração | `integracao/` (9 classes) | API + Spring + PostgreSQL de verdade: filtros, ranking em SQL igual ao Java, fotos, denúncias, desempenho, admin |
| Sistema | `sistema/FluxoCompletoSistemaTest` | O sistema inteiro num roteiro de 17 etapas, do cadastro ao bloqueio de login |

Na linha de base `v1.0.0` são **316 testes executados, todos passando**. Esses testes são a base da regressão (parte 4).

## 3.4 Padrões de código

- Nomes de classes, métodos, variáveis e mensagens **em português**, como o domínio do sistema.
- Comentários explicam **por que** algo é feito, principalmente regras de negócio e de segurança.
- Senhas: BCrypt; sessão por token guardado como hash; limite de tentativas de login.
- Nenhuma senha ou segredo em arquivo versionado (verificado na auditoria, item Q1).

## 3.5 Documentação técnica

| Documento | IC | Conteúdo | Atualizar quando |
|---|---|---|---|
| [README.md](../../README.md) | IC-13 | O que o sistema faz, estrutura de pastas, como rodar, testar e publicar, resumo da API | Muda uma funcionalidade, a estrutura ou o jeito de rodar |
| [docs/ARQUITETURA.md](../ARQUITETURA.md) | IC-13 | Banco (modelagem, backup, segurança) e infraestrutura (camadas, protocolos, observabilidade) | Muda o banco, a hospedagem ou a arquitetura |
| [docs/ihc/](../ihc/README.md) | IC-14 | Usuários, tarefas, protótipos, heurísticas e acessibilidade | Um pedido de mudança resolve um problema P ou A |
| [docs/mcs/](README.md) | IC-15 | Este processo: plano, pedidos, qualidade, auditoria | A cada pedido, reunião do CCB, auditoria ou versão |
| Comentários no código e nos arquivos de configuração | IC-06, IC-07, IC-11 | Por que cada regra e configuração existe | Junto com o código |

**Regra:** um pull request que muda o comportamento do sistema e não atualiza a documentação afetada não é aprovado (item do modelo de pull request e do checklist de auditoria).
