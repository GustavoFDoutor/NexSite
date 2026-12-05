# NexSite: Gerência de Configuração e Mudanças (MCS)

Como o NexSite controla o que muda, quem decide e como se garante que nada quebrou.

| Parte | Documento | Conteúdo |
|---|---|---|
| 1 | [Plano de gerência de configuração](1-plano-de-configuracao.md) | Papéis, os 17 itens de configuração (ICs), versionamento semântico e linha de base, branches, regras da `main`, commits, pull requests e mudanças urgentes |
| 2 | [Pedidos de mudança e o CCB](2-pedidos-de-mudanca.md) | Fluxo de aprovação, classificação, avaliação de impacto, o registro dos pedidos CR-01 a CR-20 e as atas das 6 reuniões do CCB |
| 3 | [Qualidade, modularização e documentação](3-qualidade-e-documentacao.md) | Camadas da API, organização do site, testes automáticos, padrões de código e documentação técnica |
| 4 | [Auditoria e testes de regressão](4-auditoria-e-regressao.md) | Checklists de auditoria, roteiro de regressão, modelo de relatório e as auditorias da linha de base `v1.0.0` e das versões `v1.1.0` e `v1.1.1` |

## Resumo do processo

```mermaid
flowchart LR
    A["Problema ou ideia<br/>(IHC, uso, professor)"] --> B["Pedido de mudança<br/>(issue)"]
    B --> C["Impacto +<br/>decisão do CCB"]
    C --> D["Branch<br/>cr/NN-assunto"]
    D --> E["Pull request<br/>revisão + checks"]
    E --> F["Merge na main<br/>(site publicado)"]
    F --> G["Auditoria +<br/>tag de versão"]
```

## Onde ver no GitHub

Repositório: **https://github.com/GustavoFDoutor/NexSite**

| O quê | Onde |
|---|---|
| Commits | Aba *Commits* da `main` |
| Branches | Aba *Branches* (`docs/...`, `cr/...`, `fix/...`) |
| Pull requests (com revisão e checks) | Aba *Pull requests*, inclusive os fechados |
| Pedidos de mudança | Aba *Issues*, modelo "Pedido de mudança" |
| Versões | Aba *Tags* / *Releases* (`v1.0.0` = linha de base) |
| Regra que protege a `main` | *Settings → Rules* ("Proteger main") |
