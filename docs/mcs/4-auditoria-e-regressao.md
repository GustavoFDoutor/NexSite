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

## 4.7 Auditoria da versão `v1.1.0` (antes da liberação)

Feita em 03/12/2026 sobre a `main` no commit `998ef73` (merge do PR #8) mais a branch `cr/10-rotulos-admin` (commit `a5f398a`), que ainda vai entrar por pull request. Segue o modelo da seção 4.5.

| Campo | Valor |
|---|---|
| Versão auditada | `v1.1.0` (candidata: `main` em `998ef73` + CR-10 em `a5f398a`) |
| Data | 03/12/2026 |
| Auditores | Gustavo Fernandes (gerente de configuração) e João Victor Gonçalves, que não implementou os pedidos (4.1). Conferência dele em 03/12/2026, às 20:35 ([print](evidencias/auditoria-v1.1.0-conferencia.jpg)) |
| Pedidos incluídos | CR-01, CR-02, CR-03, CR-04, CR-05, CR-06, CR-07 e CR-10 |
| Itens F1–F4 | OK, com uma observação (F2 do CR-10). Detalhes abaixo |
| Itens G1–G6, Q1–Q5 | OK. O G6 fecha com a criação das tags (veja "Fechamento"). Detalhes abaixo |
| Testes automáticos | OK: **316 testes, 0 falhas, 0 erros** (`mvn test` no PC em 03/12/2026, banco `nexsite_test`); os mesmos testes passaram no GitHub Actions nos PRs #3 a #8 |
| Roteiro manual | Todos os 16 itens feitos (V1–V3, I1, F1–F4, P1, L1, E1, D1, C1, A1 e T1), sem regressão. Detalhes abaixo |
| Não conformidades | Nenhuma |
| Conclusão | **Liberada** em 03/12/2026, depois do merge do CR-10 (PR #9) e deste fechamento (veja "Fechamento") |

### Detalhe dos itens

| Item | Resultado | Evidência |
|---|---|---|
| F1 | OK | CR-01 a CR-07 aprovados na reunião 1 e CR-10 na reunião 2 (ata, 2.5) |
| F2 | OK, com uma observação | Os diffs dos PRs #3 a #8 batem com a "Mudança proposta" de cada pedido. No CR-10, o jeito de fazer mudou (texto do `<label>` em vez de `aria-label`), porque o rótulo já existia; o desvio está explicado na ficha ("Correção na implementação") e o objetivo aprovado foi mantido |
| F3 | OK | Checks verdes nos PRs; roteiros indicados nos pedidos feitos (D1 no CR-04 e A1 no CR-05, no PC com dados de teste) |
| F4 | OK | A01–A09 e P01, P02, P03, P05, P07 e P08 marcados como resolvidos em `docs/ihc`; P04 e P06 continuam abertos (CR-08 e CR-09 adiados) |
| G1 | OK | `git log --first-parent 44df13e..main`: 8 entradas, todas merges de pull request (#1 a #8) |
| G2 | OK | PRs #3 a #8 têm o pedido no título. O #1 (documentação de IHC) levou a correção emergencial registrada depois como CR-07 (1.6); o #2 é só documentação de MCS |
| G3 | OK | Todos os 8 PRs aprovados por um membro que não é o autor (`filipivg` ou `SkilledJohn`) |
| G4 | OK | Cloudflare verde nos 8 PRs; "mvn test (API + PostgreSQL)" verde nos PRs #3 a #8 (o check foi criado pelo CR-06, no #3, e é obrigatório desde então) |
| G5 | OK | Cada PR mudou os arquivos da coluna "Documentação" do seu pedido |
| G6 | OK no fechamento | Tags `v1.0.0` (em `44df13e`) e `v1.1.0` (no merge do PR de fechamento) e a *release* com a lista dos pedidos, criadas depois do merge deste fechamento |
| Q1 | OK | `git ls-files` sem `.env`, `.dump` ou `backups/` |
| Q2 | OK | `.gitignore` continua cobrindo `.env`, `*.env`, `backups/`, `*.dump` e `backend/target/` |
| Q3 | OK | `innerHTML`/`outerHTML`/`insertAdjacentHTML` só em comentários (1 por arquivo, 11 arquivos), nenhum em código |
| Q4 | OK | `RankingParidadeTest` passou (2 casos) |
| Q5 | OK | Só a exceção documentada (`index.html`, linhas 123 a 125) |

### Roteiro manual

| Item | Resultado |
|---|---|
| V1 | OK. As 13 páginas abrem no site no ar; sem erro no console (só o 404 esperado da página "não encontrada") |
| V2 | OK (site no ar, 375 px). Início, perfil, filtros e busca sem rolagem para o lado; barra inferior fixa no início e no perfil |
| V3 | OK. Contrastes medidos no CR-01 (5,3:1 no texto âmbar, 4,9:1 no texto de exemplo, 3,2:1 nas bordas) |
| I1 | OK. Início com `main`, `h1` e "Pular para o conteúdo"; cartão da busca leva ao perfil certo (`perfil?id=3`, título igual ao nome da empresa) |
| F1 | OK. Busca "a": "10 empresas encontradas", botões só com "Ver empresa" |
| F2 | OK. `?ordem=melhores&estado=GO`: ordem e estado aplicados, explicação do ranking visível, e continuam iguais depois de recarregar |
| D1 | OK no CR-04 (PC, empresa de teste): "Cliques por visita" com 7 e 30 dias |
| A1 | OK no CR-05 (PC, admin de teste): abas com Voltar e Avançar |
| T1 | OK. Primeiro Tab na busca foca "Pular para o conteúdo", visível |
| F3 | OK (site no ar, 375 px). Filtros → estado GO → "Ver 1 empresa" → busca com `?estado=GO` e "1 empresa encontrada" |
| F4 | OK (PC, dados de teste). Busca com `estado=GO`: 2 empresas; "Limpar filtros" tirou o estado e voltou às 3 empresas |
| L1 | OK (PC, dados de teste). Senha errada: "E-mail ou senha incorretos."; pessoa e empresa vão para o início, admin vai para o painel (`admin.html#resumo`); "Sair" apaga a sessão nos três |
| P1 | OK (PC, dados de teste). Favoritar marca "♥ Favorita"; avaliação de 3 para 5 estrelas atualiza a média para 5,0; excluir pede confirmação ("Excluir a sua avaliação?") e depois mostra "Ainda não há avaliações" |
| E1 | OK (PC, dados de teste). Descrição editada e salva ("Alterações salvas!"), conferida na API; o CNPJ aparece bloqueado |
| C1 | OK (PC, dados de teste). Minha conta lista as 2 favoritas e a avaliação que sobrou; trocar senha mostra "Senha alterada" e a senha antiga deixa de entrar |

### Fechamento

As pendências que impediam a liberação foram resolvidas em 03/12/2026:

| Pendência | Como foi resolvida |
|---|---|
| Ata da reunião 2 (F1 do CR-10) | Reunião registrada na ata (2.5), com print em `evidencias/ccb-2-votacao.jpg` |
| Segundo auditor (4.1) | João Victor Gonçalves conferiu esta auditoria ([print](evidencias/auditoria-v1.1.0-conferencia.jpg)) |
| PR do CR-10 | PR #9, aprovado por outro integrante, com os checks verdes; merge em `ed8c1a2`. Rótulos novos conferidos no site no ar |
| Documentação final | CR-10 marcado como "Concluído (PR #9)" e esta conclusão atualizada, num pull request só de documentação (`docs/fechamento-v1.1.0`) |
| Tags e *release* (G6) | Criadas depois do merge do fechamento: `v1.0.0` em `44df13e` e `v1.1.0` no merge do fechamento |

A `v1.1.0` é, portanto, o merge do pull request de fechamento. O código é o mesmo do merge do PR #9; só a documentação muda.
