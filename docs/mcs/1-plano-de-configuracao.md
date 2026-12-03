# 1. Plano de Gerência de Configuração

Este plano diz **o que** do NexSite fica sob controle de configuração, **como** cada mudança entra no projeto e **quem** decide. Vale para todo o repositório [GustavoFDoutor/NexSite](https://github.com/GustavoFDoutor/NexSite) a partir da linha de base `v1.0.0`.

## 1.1 Papéis

| Papel | Quem | Responsabilidade |
|---|---|---|
| Comitê de Controle de Mudanças (CCB) | Filipi Vieira Giaconete, João Victor Gonçalves, Gustavo Fernandes e Samuel da Silva | Avaliar, aprovar, rejeitar ou adiar cada pedido de mudança (veja a [parte 2](2-pedidos-de-mudanca.md)) |
| Gerente de configuração | Gustavo Fernandes (escolhido na reunião 1 do CCB, 03/12/2026) | Manter este plano, criar as tags de versão, conferir as auditorias |
| Solicitante | Qualquer membro, professor ou usuário | Abrir o pedido de mudança com o modelo do GitHub |
| Implementador | Membro designado pelo CCB | Criar a branch, fazer a mudança e abrir o pull request |
| Revisor | Outro membro (nunca o autor) | Revisar e aprovar o pull request |

## 1.2 Itens de configuração (ICs)

Um item de configuração é qualquer parte do projeto que, se mudar, muda o sistema entregue. Todos ficam no Git; o identificador abaixo é usado nos pedidos de mudança para dizer o que será afetado.

| ID | Item | Onde fica | Tipo |
|---|---|---|---|
| IC-01 | Páginas do site (13 HTML) | `frontend/*.html` | Código-fonte (front-end) |
| IC-02 | Estilos (base + um por página) | `frontend/css/` | Código-fonte (front-end) |
| IC-03 | Scripts do site (`nucleo.js` + um por página) | `frontend/js/` | Código-fonte (front-end) |
| IC-04 | Endereço da API do site | `frontend/js/config.js` | Configuração |
| IC-05 | Cabeçalhos de segurança do site | `frontend/_headers` | Configuração |
| IC-06 | Código da API (controller, service, repository, model, dto, util, config, exception) | `backend/src/main/java/` | Código-fonte (back-end) |
| IC-07 | Configuração da API (sem senhas) | `backend/src/main/resources/application.properties` | Configuração |
| IC-08 | Dados de apoio (municípios do IBGE) | `backend/src/main/resources/municipios-ibge.csv` | Dados |
| IC-09 | Testes automáticos (unitários, integração e sistema) | `backend/src/test/` | Teste |
| IC-10 | Dependências e build da API | `backend/pom.xml`, `backend/Dockerfile` | Build |
| IC-11 | Publicação do site no Cloudflare | `wrangler.jsonc` | Configuração de implantação |
| IC-12 | Scripts de backup e restauração do banco | `scripts/` | Ferramenta |
| IC-13 | Documentação técnica | `README.md`, `docs/ARQUITETURA.md` | Documentação |
| IC-14 | Documentação de IHC | `docs/ihc/` | Documentação |
| IC-15 | Documentação de MCS (este plano, pedidos, auditorias) | `docs/mcs/` | Documentação |
| IC-16 | Modelos de pedido de mudança e de pull request | `.github/` | Processo |
| IC-17 | Regras do Git (o que nunca vai para o repositório) | `.gitignore` | Configuração |

**Fora do controle de versão, de propósito:** `backend/.env` (senha do banco e do administrador), backups do banco (`backups/`, `*.dump`) e a pasta `backend/target/` (gerada pelo build). As senhas da versão publicada ficam só nas variáveis de ambiente do Render.

## 1.3 Versionamento

O NexSite usa **versionamento semântico** (`MAIOR.MENOR.CORREÇÃO`), uma versão só para o sistema inteiro (site + API), marcada com uma **tag** do Git na `main`:

| Parte | Sobe quando | Exemplo |
|---|---|---|
| MAIOR | A API muda de um jeito que quebra o site ou dados antigos | `1.4.2` → `2.0.0` |
| MENOR | Entra uma funcionalidade nova ou um conjunto de pedidos de mudança | `1.0.0` → `1.1.0` |
| CORREÇÃO | Só correções, sem funcionalidade nova | `1.1.0` → `1.1.1` |

**Linha de base (baseline):** a tag `v1.0.0` marca a versão publicada antes deste processo começar (commit `44df13e`, "Divide o script.js em arquivos por página"). Toda mudança depois dela passa pelo fluxo de pedidos de mudança. Cada tag nova recebe, no GitHub, uma *release* com a lista dos pedidos de mudança que entraram.

## 1.4 Branches

```mermaid
gitGraph
    commit id: "44df13e" tag: "v1.0.0"
    branch docs/ihc
    commit id: "IHC"
    checkout main
    merge docs/ihc id: "PR #1"
    branch cr/01-contraste
    commit id: "CR-01"
    checkout main
    merge cr/01-contraste id: "PR CR-01"
    commit id: "release" tag: "v1.1.0"
```

| Branch | Para quê | Exemplo |
|---|---|---|
| `main` | Versão oficial. Tudo que está nela é publicado sozinho no site | — |
| `cr/<número>-<assunto>` | Implementação de um pedido de mudança aprovado | `cr/01-contraste` |
| `docs/<assunto>` | Só documentação | `docs/mcs` |
| `fix/<assunto>` | Correção urgente (ver 1.6) | `fix/login-fora-do-ar` |

**Regras da `main`** (configuradas no GitHub, regra "Proteger main"):

- ninguém envia commits direto: **tudo entra por pull request**;
- o pull request precisa de **1 aprovação** de outro membro, e uma aprovação cai se entrar commit novo depois dela;
- as conversas da revisão precisam estar resolvidas;
- a `main` não pode ser apagada nem reescrita (*force push* bloqueado).

## 1.5 Commits e pull requests

- **Mensagem de commit** em português, no imperativo ou descritiva, com o número do pedido quando houver: `CR-01: escurece o âmbar dos textos (contraste 5,3:1)`.
- **Um assunto por branch.** Um pull request resolve um pedido de mudança (ou um grupo pequeno do mesmo assunto, se o CCB juntar).
- O pull request usa o modelo de `.github/pull_request_template.md`: qual pedido resolve, o que mudou, ICs afetados, como foi testado.
- **Checks automáticos no pull request:**
  - *Workers Builds: nexsite* (Cloudflare): publica uma prévia do site daquela branch, sem mexer no site oficial;
  - *Testes de regressão* (GitHub Actions, pedido CR-06): roda os testes da API a cada pull request.

## 1.6 Mudança urgente

Se o site oficial quebrar, o implementador pode abrir a branch `fix/...` e o pull request antes da reunião do CCB, desde que outro membro aprove o pull request. O pedido de mudança é registrado no mesmo dia, com a classificação **Emergencial**, e o CCB confirma (ou manda desfazer) na reunião seguinte. Exemplo real: CR-07.

## 1.7 Ferramentas

| Para quê | Ferramenta |
|---|---|
| Controle de versão | Git + GitHub (branches, tags, pull requests, regra "Proteger main") |
| Registro dos pedidos de mudança | GitHub Issues com o modelo "Pedido de mudança" e a tabela da [parte 2](2-pedidos-de-mudanca.md) |
| Build e testes da API | Maven (`mvn test`) e GitHub Actions |
| Publicação | Cloudflare Workers (site), Render (API), Neon (banco) |
