# 4. Auditoria e testes de regressão

A **auditoria** confere se o que foi aprovado é o que foi feito, e se o que está no repositório é o que a documentação diz. Os **testes de regressão** conferem se uma mudança não quebrou o que já funcionava.

## 4.1 Quando auditar

| Momento | Tipo | Quem |
|---|---|---|
| Antes de cada tag de versão (`v1.1.0`, `v1.2.0`…) | Auditoria completa (4.2 e 4.3) | Gerente de configuração + 1 membro que não implementou os pedidos da versão |
| Em cada pull request | Itens G2–G5 e a regressão (4.4), pelo revisor | Revisor do pull request |
| Na linha de base `v1.0.0` | Auditoria completa, para servir de ponto de partida (4.6) | Equipe |

## 4.2 Auditoria funcional (o que foi aprovado foi feito?)

| Item | Verificação | Como conferir |
|---|---|---|
| F1 | Cada pedido marcado como **Concluído** tem decisão de aprovação do CCB registrada | Tabela 2.4 e ata (2.5) |
| F2 | O que foi implementado é o que o CCB aprovou (sem coisas a mais) | Comparar a "Mudança proposta" do pedido com o diff do pull request |
| F3 | Os testes de regressão indicados no pedido foram feitos e passaram | Checks do pull request e roteiro manual (4.4) marcado no pull request |
| F4 | Os problemas P/A resolvidos estão marcados como resolvidos em `docs/ihc` | `docs/ihc/4-heuristicas-nielsen.md` e `5-acessibilidade.md` |

## 4.3 Auditoria física e de processo (o repositório está como deveria?)

| Item | Verificação | Como conferir |
|---|---|---|
| G1 | Nenhum commit entrou na `main` sem pull request depois da linha de base | `git log --first-parent v1.0.0..main`: cada entrada deve ser um merge de pull request |
| G2 | Cada pull request cita o pedido de mudança que resolve | Título ou descrição do pull request (modelo em `.github/`) |
| G3 | Cada pull request foi aprovado por outra pessoa que não o autor | Aba "Reviews" do pull request |
| G4 | Os checks estavam verdes no merge (Cloudflare e testes) | Aba "Checks" do pull request |
| G5 | A documentação afetada foi atualizada junto | Coluna "Documentação" do pedido × arquivos do pull request |
| G6 | A tag da versão existe e a *release* lista os pedidos que entraram | Página "Releases" do GitHub |
| Q1 | Nenhuma senha, `.env` ou backup do banco está no repositório | `git ls-files \| grep -iE '\.env$\|\.dump$\|backups/'` deve sair vazio |
| Q2 | O `.gitignore` continua cobrindo `.env`, backups e `target/` | Ler o `.gitignore` (IC-17) |
| Q3 | Dados da API entram no HTML só com `textContent` | `grep -rn "innerHTML\|outerHTML\|insertAdjacentHTML" frontend/js`: só pode aparecer em comentário |
| Q4 | Fórmula do ranking igual em Java e SQL | `RankingParidadeTest` passando |
| Q5 | Sem `style=""`, `<style>` ou `onclick` nos HTML | `grep` nos `frontend/*.html`; exceção documentada: alturas das barrinhas do gráfico ilustrativo da home |

## 4.4 Testes de regressão

### Automáticos

`mvn test` dentro de `backend` (unitários, integração e sistema; veja a [parte 3](3-qualidade-e-documentacao.md#33-testes-automáticos)). Depois do pedido CR-06, rodam sozinhos no GitHub Actions em todo pull request, e o merge só é liberado com eles verdes.

**Regra:** todo pedido que corrige um defeito da API ganha um teste que falhava antes da correção e passa depois, e esse teste fica para sempre na regressão.

### Roteiro manual (site)

O site (HTML, CSS e JS) não tem testes automáticos. O revisor usa a **prévia do Cloudflare** do pull request, ou o site rodando no PC, e marca os itens que o pedido indicou:

| Item | Roteiro | Resultado esperado |
|---|---|---|
| V1 | Abrir as 13 páginas no computador (1280 px) | Layout igual ao das telas de [alta fidelidade](../ihc/3-prototipos.md); sem erro no console |
| V2 | Abrir início, busca, perfil e filtros no celular (375–500 px) | Barra inferior, faixas laterais e barra de contato do perfil funcionando; sem rolagem para o lado |
| V3 | Conferir textos e bordas alterados | Contraste mínimo de 4,5:1 (texto) e 3:1 (bordas) |
| I1 | Início: categorias, destaques, novidades | Cartões levam ao perfil certo |
| F1 | Buscar por nome e por categoria | Lista e contador "N empresas encontradas" corretos |
| F2 | Filtrar por estado, cidade e preço; mudar a ordem | Filtros e ordem ficam no endereço (`?q=`, `?ordem=`, `?p=`) e sobrevivem ao recarregar |
| F3 | No celular: Filtrar → escolher → voltar | Lista filtrada |
| F4 | "Limpar filtros" | Volta à lista completa |
| P1 | Perfil: favoritar, avaliar, editar e excluir a avaliação | Nota e contagem atualizam; confirmação antes de excluir |
| L1 | Entrar e sair como pessoa, empresa e admin | Cada perfil vai para a página certa; senha errada mostra mensagem |
| E1 | Empresa: editar o anúncio e salvar | "Salvo" aparece; CNPJ não editável |
| D1 | Empresa: painel Desempenho (7 e 30 dias) | Números de visitas e cliques coerentes |
| C1 | Pessoa: Minha conta (favoritas, avaliações, trocar senha) | Listas corretas |
| A1 | Admin: trocar de aba, ocultar avaliação, suspender e reativar conta | Ação feita e desfeita; confirmação antes |
| T1 | Navegar só com o teclado (Tab, Enter, Esc) em início, busca e perfil | Foco sempre visível e na ordem da tela |

**Cuidado:** os roteiros com login são feitos no PC ou na prévia, com dados de teste, nunca com contas reais do site oficial.

## 4.5 Relatório de auditoria (modelo)

Copiar esta tabela para cada versão auditada.

| Campo | Valor |
|---|---|
| Versão auditada | `vX.Y.Z` (commit `xxxxxxx`) |
| Data | DD/MM/AAAA |
| Auditores | |
| Pedidos incluídos | CR-.. |
| Itens F1–F4 | OK / falhas |
| Itens G1–G6, Q1–Q5 | OK / falhas |
| Testes automáticos | N executados, N falhas |
| Roteiro manual | Itens feitos e resultado |
| Não conformidades | O que falhou e o pedido de mudança aberto para corrigir |
| Conclusão | Liberada / Não liberada |

## 4.6 Auditoria da linha de base `v1.0.0`

Feita em 03/12/2026 sobre o commit `44df13e` da `main`, antes do processo de pedidos de mudança começar.

| Item | Resultado | Observação |
|---|---|---|
| G1 | **Não se aplica** | Os 15 commits até a linha de base entraram direto na `main`, antes da regra "Proteger main". A partir de `v1.0.0`, tudo entra por pull request |
| Q1 | OK | Nenhum `.env`, backup ou `.dump` rastreado pelo Git |
| Q2 | OK | `.gitignore` cobre `.env`, `*.env`, `backups/`, `*.dump` e `backend/target/` |
| Q3 | OK | `innerHTML` só aparece nos comentários que repetem a regra (11 ocorrências, nenhuma em código) |
| Q4 | OK | `RankingParidadeTest` passando (veja os testes automáticos abaixo) |
| Q5 | OK | Só a exceção documentada (`index.html`, 3 linhas com as alturas do gráfico ilustrativo) |
| Testes automáticos | OK: **316 testes, 0 falhas, 0 erros** | `mvn test` no PC em 03/12/2026, banco `nexsite_test` (relatórios em `backend/target/surefire-reports`) |
| Roteiro manual | OK | Fluxos de pessoa, empresa e admin verificados depois da divisão do `script.js` (commit `44df13e`), sem regressão |
| Problemas conhecidos | 16 códigos (14 problemas, porque P05 = A01 e P07 = A02) | P01–P08 e A01–A08 de `docs/ihc`, registrados como pedidos CR-01 a CR-05, CR-08 e CR-09 |
| **Conclusão** | **Linha de base aprovada para receber a tag `v1.0.0`** | |
