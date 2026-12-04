# 2. Pedidos de mudança (Change Requests) e o CCB

Toda mudança no NexSite depois da linha de base `v1.0.0` começa como um **pedido de mudança** (CR), é avaliada pelo **Comitê de Controle de Mudanças (CCB)** e só então é implementada, revisada e liberada.

## 2.1 Fluxo de um pedido

```mermaid
flowchart TD
    A["Registrado<br/>(issue com o modelo 'Pedido de mudança')"] --> B["Classificação e avaliação de impacto<br/>(gerente de configuração + implementador)"]
    B --> C{"Reunião do CCB"}
    C -- Rejeitado --> R["Rejeitado<br/>(motivo registrado, issue fechada)"]
    C -- Adiado --> D["Adiado<br/>(volta na próxima reunião)"]
    D --> C
    C -- Aprovado --> E["Em implementação<br/>(branch cr/NN-assunto)"]
    E --> F["Em revisão<br/>(pull request + checks automáticos)"]
    F -- Pedidos de ajuste --> E
    F -- "1 aprovação + checks verdes" --> G["Concluído<br/>(merge na main, site publicado)"]
    G --> H["Auditado e liberado<br/>(checklist da parte 4 + tag de versão)"]
```

**Regras do CCB:**

- Membros: os quatro integrantes do grupo. **Quórum:** 3 membros. **Decisão:** maioria simples; em empate, o pedido é adiado.
- Quem pediu ou vai implementar pode votar, mas o revisor do pull request precisa ser outra pessoa.
- Cada decisão é registrada na tabela 2.4 (data, decisão, votos) e como comentário na issue do pedido.
- Pedido **Emergencial** (site oficial quebrado) pode ser implementado antes da reunião e é confirmado na reunião seguinte (plano, item 1.6).

## 2.2 Classificação

| Campo | Valores |
|---|---|
| **Tipo** | **Corretiva** (corrige um defeito) · **Adaptativa** (ajusta a uma mudança de ambiente, ferramenta ou plataforma) · **Perfectiva** (melhora algo que já funciona) · **Preventiva** (evita problemas futuros) |
| **Origem** | Avaliação heurística (P01–P08), auditoria de acessibilidade (A01–A08), falha encontrada em uso, pedido de usuário ou do professor |
| **Prioridade** | **Alta** (afeta muitas pessoas ou a acessibilidade básica; entra na próxima versão) · **Média** (afeta uma tarefa; entra assim que possível) · **Baixa** (cosmético ou melhoria; quando houver tempo) |
| **Urgência** | **Normal** (espera a reunião do CCB) · **Emergencial** (site oficial quebrado) |
| **Tamanho** | **P** (até 2 h) · **M** (até 1 dia) · **G** (mais de 1 dia) |

## 2.3 Avaliação de impacto

Cada pedido responde, antes de ir ao CCB:

1. **ICs afetados**: quais itens da [tabela de ICs](1-plano-de-configuracao.md#12-itens-de-configuração-ics) e quais arquivos.
2. **Esforço estimado** em horas.
3. **Risco**: o que pode quebrar e quem sente.
4. **Testes de regressão**: quais testes automáticos e quais itens do roteiro manual (parte 4) precisam passar.
5. **Documentação a atualizar**.
6. **Regras do projeto tocadas** (ex.: dados da API sempre com `textContent`; fórmula do ranking igual em Java e SQL).

## 2.4 Registro dos pedidos

| CR | Título | Tipo | Origem | Prioridade | Tamanho | Decisão do CCB | Situação |
|---|---|---|---|---|---|---|---|
| [CR-01](#cr-01-contraste-das-cores) | Contraste das cores (âmbar, texto de exemplo, borda dos campos) | Corretiva | A01/P05, A05, A06 | Alta | P | Aprovado em 03/12/2026 (4 a 0) | Concluído (PR #4) |
| [CR-02](#cr-02-rótulos-e-foco-nos-campos-de-busca-e-filtro) | Rótulos e foco nos campos de busca e filtro | Corretiva | A02/P07, A07 | Alta | M | Aprovado em 03/12/2026 (4 a 0) | Concluído (PR #5) |
| [CR-03](#cr-03-estrutura-das-páginas-h1-main-e-pular-para-o-conteúdo) | Estrutura das páginas: `h1`, `main` e "Pular para o conteúdo" | Corretiva | A03, A04, A08 | Média | M | Aprovado em 03/12/2026 (4 a 0) | Concluído (PR #6) |
| [CR-04](#cr-04-taxa-de-contato-acima-de-100) | Taxa de contato acima de 100% | Corretiva | P01 | Média | P ou M | Aprovado em 03/12/2026 (4 a 0), opção A | Concluído (PR #7) |
| [CR-05](#cr-05-consistência-e-navegação-do-admin) | Consistência: abas do admin com Voltar, aviso no lugar do `alert()`, nome único do botão | Corretiva | P02, P03, P08 | Baixa | P | Aprovado em 03/12/2026 (4 a 0) | Concluído (PR #8) |
| [CR-06](#cr-06-testes-de-regressão-automáticos-nos-pull-requests) | Testes de regressão automáticos nos pull requests | Preventiva | Processo de MCS | Alta | M | Aprovado em 03/12/2026 (4 a 0) | Concluído (PR #3) |
| [CR-07](#cr-07-prévias-do-site-por-branch-no-cloudflare) | Prévias do site por branch no Cloudflare | Adaptativa | Falha do check no PR #1 | Alta (Emergencial) | P | Confirmado em 03/12/2026 (4 a 0) | Concluído (PR #1) |
| [CR-08](#cr-08-filtros-ativos-visíveis-no-celular) | Filtros ativos visíveis no celular | Perfectiva | P04 | Baixa | M | Adiado em 03/12/2026 (4 a 0) | Adiado |
| [CR-09](#cr-09-página-de-ajuda) | Página de Ajuda | Perfectiva | P06 | Baixa | M | Adiado em 03/12/2026 (4 a 0) | Adiado |
| [CR-10](#cr-10-rótulos-nas-buscas-da-administração) | Rótulos nas buscas da Administração | Corretiva | Encontrado ao implementar o CR-02 | Baixa | P | Aprovado em 03/12/2026 (3 a 0, 1 ausente) | Concluído (PR #9) |
| [CR-11](#cr-11-confirmação-antes-de-trocar-o-plano) | Confirmação antes de trocar o plano do anúncio | Corretiva | Teste completo do sistema | Média | P | Aprovado em 04/12/2026 (4 a 0) | Concluído (PR #11) |
| [CR-12](#cr-12-painel-de-exemplo-da-página-inicial) | Painel de exemplo da página inicial igual ao painel real | Corretiva | Teste completo do sistema | Baixa | P | Aprovado em 04/12/2026 (4 a 0) | Concluído (PR #12) |
| [CR-13](#cr-13-texto-do-compare-sem-prometer-o-que-não-existe) | Texto do "Compare" sem prometer o que não existe | Corretiva | Teste completo do sistema | Baixa | P | Aprovado em 04/12/2026 (4 a 0) | Concluído (PR #13) |
| [CR-14](#cr-14-mensagem-de-erro-antiga-no-cadastro) | Mensagem de erro antiga no cadastro | Corretiva | Teste completo do sistema | Baixa | P | Aprovado em 04/12/2026 (4 a 0) | Concluído (PR #14) |
| [CR-15](#cr-15-link-entrar-do-filtro-de-favoritas-com-filtros-antigos) | Link "Entrar" do filtro de favoritas com filtros antigos | Corretiva | Teste completo da `v1.1.1` | Baixa | P | Aprovado em 04/12/2026 (4 a 0) | Implementado (branch `cr/15-link-favoritas`) |
| [CR-16](#cr-16-botão-de-favoritar-escondido-para-empresa-e-admin) | Botão de favoritar escondido para empresa e admin | Corretiva | Teste completo do sistema (achado 5) | Baixa | P | Aprovado em 04/12/2026 (4 a 0) | Implementado (branch `cr/16-esconder-favoritar`) |
| [CR-17](#cr-17-nome-da-empresa-no-botão-de-favoritar) | Nome da empresa no botão de favoritar (leitor de tela) | Corretiva | Teste completo do sistema (achado 8) | Baixa | P | Aprovado em 04/12/2026 (4 a 0) | Implementado (branch `cr/17-nome-no-favorito`) |
| [CR-18](#cr-18-comentário-errado-sobre-a-contagem-de-cliques) | Comentário errado sobre a contagem de cliques | Corretiva | Teste completo do sistema (achado 9) | Baixa | P | Aprovado em 04/12/2026 (4 a 0) | Implementado (branch `cr/18-comentario-cliques`) |
<<<<<<< HEAD
| [CR-19](#cr-19-denunciar-de-novo-depois-de-recarregar) | "Denunciar" de novo depois de recarregar | Corretiva | Teste completo do sistema (achado 6) | Baixa | M | Adiado em 04/12/2026 (4 a 0); reaberto, em votação na reunião 5 | Implementado (branch `cr/19-denuncia-marcada`) |
| [CR-20](#cr-20-editar-o-próprio-nome) | Editar o próprio nome em Minha conta | Perfectiva | Teste completo do sistema (achado 7) | Baixa | M | Adiado em 04/12/2026 (4 a 0); reaberto e aprovado em 04/12/2026 (4 a 0), na reunião 5 | Implementado (branch `cr/20-editar-nome`) |
=======
| [CR-19](#cr-19-denunciar-de-novo-depois-de-recarregar) | "Denunciar" de novo depois de recarregar | Corretiva | Teste completo do sistema (achado 6) | Baixa | M | Adiado em 04/12/2026 (4 a 0); reaberto e aprovado em 04/12/2026 (4 a 0), na reunião 5 | Implementado (branch `cr/19-denuncia-marcada`) |
| [CR-20](#cr-20-editar-o-próprio-nome) | Editar o próprio nome em Minha conta | Perfectiva | Teste completo do sistema (achado 7) | Baixa | M | Adiado em 04/12/2026 (4 a 0) | Adiado |
>>>>>>> cr/19-denuncia-marcada

As colunas **Decisão do CCB** e **Situação** são atualizadas depois de cada reunião, no formato `Aprovado em DD/MM/AAAA (4 a 0)`. A reunião está registrada na ata (2.5).

---

### CR-01: Contraste das cores

| Campo | Valor |
|---|---|
| Registrado em | 03/12/2026 |
| Solicitante | Equipe (avaliação de IHC) |
| Tipo · Prioridade · Tamanho | Corretiva · Alta · P (cerca de 2 h) |
| Descrição | Textos em âmbar `#D98F1F` (nota "★ 4,5", tipo, "Novo", "Patrocinado") têm contraste de 2,4 a 2,7:1; o texto de exemplo dos campos `#9498A3` tem 2,9:1; a borda dos campos `#DEE1E8` tem 1,3:1. A WCAG pede 4,5:1 para texto e 3:1 para bordas. |
| Mudança proposta | Âmbar dos textos para `#8A5A00` (5,3:1); texto de exemplo para `#6B7080` (4,9:1); borda dos campos para `#8A8F9C` (3,2:1). O âmbar das estrelas (ícone) não muda. |
| ICs afetados | IC-02: `frontend/css/base.css` (âmbar e borda), `frontend/css/index.css` e `frontend/css/login.css` (texto de exemplo) |
| Risco | Baixo. Só cores; a identidade visual continua a mesma, com um âmbar mais escuro |
| Testes de regressão | Roteiro manual da parte 4 (itens V1–V3: telas no computador e no celular); recalcular os contrastes |
| Documentação | `docs/ihc/5-acessibilidade.md` (tabela de contraste passa a "Atende"); `docs/ihc/3-prototipos.md` (tabela de identidade visual) |
| Decisão do CCB | **Aprovado** em 03/12/2026 (4 a 0) |

### CR-02: Rótulos e foco nos campos de busca e filtro

| Campo | Valor |
|---|---|
| Registrado em | 03/12/2026 |
| Solicitante | Equipe (avaliação de IHC) |
| Tipo · Prioridade · Tamanho | Corretiva · Alta · M (cerca de 4 h) |
| Descrição | Estado, cidade, preço mínimo e máximo (Busca e Filtros) e a caixa de busca do topo (`name="q"`) não têm rótulo: o leitor de tela só lê o texto de exemplo, que some ao digitar. A caixa de busca também tira o contorno de foco (`outline: none`) e não põe outro. |
| Mudança proposta | `<label>` ligado a cada filtro (pode ficar visível ou só para leitor de tela) e `aria-label="Buscar empresas"` na busca do topo; contorno na barra de busca com `:focus-within`. Os `id` e `name` dos campos não mudam. |
| ICs afetados | IC-01: `busca.html`, `filtros.html` e as 10 páginas com a busca do topo; IC-02: `css/base.css` |
| Risco | Baixo. Os scripts procuram os campos pelo `id`, que fica igual |
| Testes de regressão | Roteiro manual F1–F4 (busca, filtros na URL, filtros no celular) e T1 (teclado) |
| Documentação | `docs/ihc/5-acessibilidade.md` e `docs/ihc/4-heuristicas-nielsen.md` (A02, A07, P07 resolvidos) |
| Decisão do CCB | **Aprovado** em 03/12/2026 (4 a 0) |

### CR-03: Estrutura das páginas: `h1`, `main` e "Pular para o conteúdo"

| Campo | Valor |
|---|---|
| Registrado em | 03/12/2026 |
| Solicitante | Equipe (avaliação de IHC) |
| Tipo · Prioridade · Tamanho | Corretiva · Média · M (cerca de 4 h) |
| Descrição | Busca e Entrar não têm título `h1`; Início, Criar conta, Entrar e Filtros não marcam a região principal com `<main>`; não existe link para pular o cabeçalho. |
| Mudança proposta | `h1` em `busca.html` e `login.html` (visualmente igual ao título atual); `<main id="conteudo">` nas 4 páginas; link "Pular para o conteúdo" escondido, que aparece ao receber foco, no começo de todas as páginas. |
| ICs afetados | IC-01: as 13 páginas (link) e `index.html`, `cadastro.html`, `login.html`, `filtros.html`, `busca.html`; IC-02: `css/base.css` |
| Risco | Médio. Regras de CSS que dependem da estrutura (ex.: filhos diretos do `body`) podem mudar o layout; conferir todas as telas |
| Testes de regressão | Roteiro manual V1–V3 (todas as telas, computador e celular) e T1 (teclado) |
| Documentação | `docs/ihc/5-acessibilidade.md` (A03, A04, A08) |
| Decisão do CCB | **Aprovado** em 03/12/2026 (4 a 0) |

### CR-04: Taxa de contato acima de 100%

| Campo | Valor |
|---|---|
| Registrado em | 03/12/2026 |
| Solicitante | Equipe (avaliação de IHC) |
| Tipo · Prioridade · Tamanho | Corretiva · Média · P (opção A) ou M (opção B) |
| Descrição | No painel Desempenho, a "Taxa de contato" pode passar de 100% (no teste: "300%, 3 cliques a cada 1 visita"): cada pessoa conta uma visita por dia, mas cada clique conta separado. A empresa pode achar que o número está errado. |
| Mudança proposta | **Opção A (só o site):** trocar a porcentagem por "cliques por visita" (ex.: "3 cliques por visita"). **Opção B (API + site):** contar pessoas que clicaram (uma por dia), como já acontece com as visitas, e manter a porcentagem. O CCB escolhe a opção. |
| ICs afetados | A: IC-03 `js/desempenho.js` (linhas 73–77). B: além disso, IC-06 `service/MetricaService.java`, `repository/MetricaEmpresaRepository.java`, `dto/DesempenhoDTO.java`, e IC-09 `DesempenhoTest.java` |
| Risco | A: baixo. B: médio, muda a regra de contagem e os números já mostrados às empresas |
| Testes de regressão | `mvn test` (em especial `DesempenhoTest` e o teste de sistema); roteiro manual D1 (painel Desempenho) |
| Documentação | `docs/ihc/4-heuristicas-nielsen.md` (P01); README, se mudar a regra de contagem |
| Decisão do CCB | **Aprovado** em 03/12/2026 (4 a 0), com a **opção A** (trocar o texto para "cliques por visita") |

### CR-05: Consistência e navegação do admin

| Campo | Valor |
|---|---|
| Registrado em | 03/12/2026 |
| Solicitante | Equipe (avaliação de IHC) |
| Tipo · Prioridade · Tamanho | Corretiva · Baixa · P (cerca de 2 h) |
| Descrição | (P02) As abas da Administração não acompanham Voltar e Avançar do navegador. (P03) O mesmo botão se chama "Conhecer empresa" no início e "Ver empresa" na busca. (P08) Resta um `alert()` do navegador quando falha a abertura do perfil da própria empresa pelo cabeçalho. |
| Mudança proposta | Trocar de aba também no evento `hashchange` e usar `pushState` ao clicar numa aba; usar "Ver empresa" nas duas páginas; trocar o `alert()` pelo aviso do site (`mostrarAviso`). |
| ICs afetados | IC-03: `js/admin.js` (troca de aba, linhas 104 e 575), `js/nucleo.js` (textos dos cartões, linhas 469 e 482; `alert`, linha 592) |
| Risco | Baixo. Atenção: desde o CR-03, o link "Pular para o conteúdo" usa o endereço `#conteudo`; a troca de aba pelo endereço precisa ignorar o que não for nome de aba |
| Testes de regressão | Roteiro manual A1 (abas do admin com Voltar/Avançar), I1 (início) e F1 (busca) |
| Documentação | `docs/ihc/4-heuristicas-nielsen.md` e `docs/ihc/2-tarefas-e-dialogo.md` (P08) |
| Decisão do CCB | **Aprovado** em 03/12/2026 (4 a 0) |

### CR-06: Testes de regressão automáticos nos pull requests

| Campo | Valor |
|---|---|
| Registrado em | 03/12/2026 |
| Solicitante | Equipe (processo de MCS) |
| Tipo · Prioridade · Tamanho | Preventiva · Alta · M (cerca de 4 h) |
| Descrição | Hoje os testes da API (`mvn test`) só rodam no computador de quem lembra de rodar. Um pull request pode quebrar a API sem ninguém ver antes do merge. |
| Mudança proposta | Fluxo do GitHub Actions que, a cada pull request e a cada merge na `main`, sobe um PostgreSQL temporário, cria o banco `nexsite_test` e roda `mvn test`. Nenhuma senha no arquivo: o banco temporário aceita conexão sem senha e só existe durante o teste. Depois, a regra "Proteger main" passa a exigir esse check verde. |
| ICs afetados | Novo arquivo em IC-16 (`.github/workflows/testes.yml`); IC-13 (README, seção Testes); configuração da regra "Proteger main" no GitHub |
| Risco | Baixo para o sistema (não muda código); um teste instável passaria a bloquear merges |
| Testes de regressão | O próprio fluxo rodando verde no pull request que o cria |
| Documentação | README (seção Testes) e parte 4 deste documento |
| Decisão do CCB | **Aprovado** em 03/12/2026 (4 a 0) |

### CR-07: Prévias do site por branch no Cloudflare

| Campo | Valor |
|---|---|
| Registrado em | 03/12/2026 |
| Solicitante | Gustavo Fernandes |
| Tipo · Prioridade · Urgência · Tamanho | Adaptativa · Alta · **Emergencial** · P (menos de 1 h) |
| Descrição | O check "Workers Builds: nexsite" falhou no PR #1. O log do Cloudflare mostrou que, para branches que não são a `main`, ele roda `npx wrangler preview`, que exige um bloco `previews` no `wrangler.jsonc`. Sem a correção, todo pull request apareceria com falha. |
| Mudança feita | Bloco `"previews": {}` no `wrangler.jsonc`. Cada branch ganha uma prévia do site num endereço próprio; o site oficial (`main`, `npx wrangler deploy`) não muda. |
| ICs afetados | IC-11: `wrangler.jsonc` |
| Risco | Baixo. Verificado: o check passou no commit `99eb36a` (branch `docs/ihc`) |
| Implementação | Commit `99eb36a` em `docs/ihc` (PR #1) e a mesma mudança, copiada, no commit `4503876` em `docs/mcs` |
| Decisão do CCB | **Confirmado** em 03/12/2026 (4 a 0) |

### CR-08: Filtros ativos visíveis no celular

| Campo | Valor |
|---|---|
| Registrado em | 03/12/2026 |
| Solicitante | Equipe (avaliação de IHC) |
| Tipo · Prioridade · Tamanho | Perfectiva · Baixa · M (cerca de 4 h) |
| Descrição | No celular, os filtros ficam em outra tela; ao voltar para a lista, não há resumo de quais filtros estão ativos além do número de resultados. |
| Mudança proposta | Etiquetas removíveis acima da lista ("Goiás ×", "Até R$ 100 ×"), montadas a partir dos filtros da URL. Textos inseridos com `textContent`. |
| ICs afetados | IC-03 `js/busca.js`; IC-02 `css/busca.css`; IC-01 `busca.html` |
| Risco | Baixo |
| Testes de regressão | Roteiro manual F1–F4 |
| Documentação | `docs/ihc/4-heuristicas-nielsen.md` (P04) |
| Decisão do CCB | **Adiado** em 03/12/2026 (4 a 0) para a próxima versão |

### CR-09: Página de Ajuda

| Campo | Valor |
|---|---|
| Registrado em | 03/12/2026 |
| Solicitante | Equipe (avaliação de IHC) |
| Tipo · Prioridade · Tamanho | Perfectiva · Baixa · M (cerca de 4 h) |
| Descrição | Não há página de ajuda ou perguntas frequentes (como funcionam os planos, o que é a categoria principal, como a nota e o ranking são calculados). |
| Mudança proposta | Página `ajuda.html` curta, no mesmo padrão de `termos.html`, com link no rodapé das páginas públicas. |
| ICs afetados | IC-01 (nova página e rodapés), IC-02 (`css/legal.css` reaproveitado) |
| Risco | Baixo. O texto precisa descrever o comportamento real (ex.: o ranking pesa a quantidade de avaliações) |
| Testes de regressão | Roteiro manual V1 (rodapé de todas as páginas públicas) |
| Documentação | README (lista de páginas), `docs/ihc/4-heuristicas-nielsen.md` (P06) |
| Decisão do CCB | **Adiado** em 03/12/2026 (4 a 0) para a próxima versão |

### CR-10: Rótulos nas buscas da Administração

| Campo | Valor |
|---|---|
| Registrado em | 03/12/2026 |
| Solicitante | Gustavo Fernandes (ao implementar o CR-02) |
| Tipo · Prioridade · Tamanho | Corretiva · Baixa · P (menos de 1 h) |
| Descrição | As duas caixas de busca da Administração ("Nome, e-mail ou CNPJ" e "Nome ou e-mail") não têm rótulo acessível, só o texto de exemplo. É o mesmo problema do A02, mas esses campos não estavam no CR-02 aprovado, então não foram alterados nele. |
| Correção na implementação | Ao implementar, a análise mostrou que o diagnóstico estava errado: os dois campos **já tinham** rótulo escondido (`<label class="sr-only">`) desde a primeira versão, só que genérico ("Buscar empresa" e "Buscar pessoa"). Pôr `aria-label`, como proposto, substituiria esse rótulo e deixaria dois nomes no campo. Por isso a mudança feita foi **trocar o texto dos dois `<label>`** pelos textos aprovados, sem `aria-label`. O objetivo aprovado (o leitor de tela dizer o que cada busca aceita) foi mantido; só mudou o jeito de fazer. Registrado na auditoria como A09 em `docs/ihc/5-acessibilidade.md`. |
| Mudança proposta | `aria-label` nos dois campos ("Buscar empresas por nome, e-mail ou CNPJ" e "Buscar pessoas por nome ou e-mail"). |
| ICs afetados | IC-01: `admin.html` (campos `qEmpresas` e `qPessoas`) |
| Risco | Baixo. Os `id` não mudam |
| Testes de regressão | Roteiro manual A1 (Administração) |
| Documentação | `docs/ihc/5-acessibilidade.md` (A09) |
| Decisão do CCB | **Aprovado** em 03/12/2026 (3 a 0, com 1 ausente), na reunião 2. A forma de fazer mudou depois da aprovação (veja "Correção na implementação") |

### CR-11: Confirmação antes de trocar o plano do anúncio

| Campo | Valor |
|---|---|
| Registrado em | 03/12/2026 |
| Solicitante | Gustavo Fernandes (teste completo do sistema antes da entrega) |
| Tipo · Prioridade · Tamanho | Corretiva · Média · P (menos de 1 h) |
| Descrição | Em "Minha empresa", um clique em "Normal" ou "Patrocinado" troca o plano na hora, sem perguntar. Quem ainda está no período grátis perde os dias que faltam sem aviso, e um clique sem querer já muda o plano. |
| Mudança proposta | Antes de trocar, abrir a mesma tela de confirmação usada no resto do site ("Mudar para Patrocinado?", com Cancelar e Mudar plano). Se a empresa ainda estiver no grátis, o texto avisa que os dias grátis que faltam serão perdidos. Cancelar não muda nada. |
| ICs afetados | IC-01: `js/editar-empresa.js` |
| Risco | Baixo. A API (`PUT /api/empresas/minha/plano`) não muda |
| Testes de regressão | Roteiro manual E1 (empresa); testes automáticos sem mudança |
| Documentação | Esta ficha |
| Decisão do CCB | **Aprovado** em 04/12/2026 (4 a 0), na reunião 3 |

### CR-12: Painel de exemplo da página inicial

| Campo | Valor |
|---|---|
| Registrado em | 03/12/2026 |
| Solicitante | Gustavo Fernandes (teste completo do sistema antes da entrega) |
| Tipo · Prioridade · Tamanho | Corretiva · Baixa · P (menos de 1 h) |
| Descrição | O painel de exemplo da página inicial ainda mostra "CTR 6,77%", que o CR-04 trocou no painel real, e diz que o painel fica em "Minha empresa", mas no menu ele se chama "Desempenho". |
| Mudança proposta | No exemplo, trocar "CTR" pela mesma medida do painel real (cliques por visita, com número fictício; as visitas fictícias passam de 12.450 para 1.245, para a conta 843 ÷ 1.245 ≈ 0,7 fechar) e "Minha empresa" por "Desempenho" no aviso e na descrição para leitor de tela. |
| ICs afetados | IC-01: `index.html` |
| Risco | Baixo. Só texto |
| Testes de regressão | Roteiro manual V1 e I1 |
| Documentação | Esta ficha |
| Decisão do CCB | **Aprovado** em 04/12/2026 (4 a 0), na reunião 3 |

### CR-13: Texto do "Compare" sem prometer o que não existe

| Campo | Valor |
|---|---|
| Registrado em | 03/12/2026 |
| Solicitante | Gustavo Fernandes (teste completo do sistema antes da entrega) |
| Tipo · Prioridade · Tamanho | Corretiva · Baixa · P (menos de 1 h) |
| Descrição | O passo 3 da página inicial diz "Analise as empresas encontradas lado a lado" e a página de login fala em "comparar opções", mas o site não tem tela de comparação lado a lado. |
| Mudança proposta | Passo 3: "Veja preço, nota e cidade de cada empresa nos cartões da busca." Login: "Acesse para favoritar e avaliar empresas." |
| ICs afetados | IC-01: `index.html`, `login.html` |
| Risco | Baixo. Só texto |
| Testes de regressão | Roteiro manual V1 e I1 |
| Documentação | Esta ficha |
| Decisão do CCB | **Aprovado** em 04/12/2026 (4 a 0), na reunião 3 |

### CR-14: Mensagem de erro antiga no cadastro

| Campo | Valor |
|---|---|
| Registrado em | 03/12/2026 |
| Solicitante | Gustavo Fernandes (teste completo do sistema antes da entrega) |
| Tipo · Prioridade · Tamanho | Corretiva · Baixa · P (menos de 1 h) |
| Descrição | No cadastro, depois de um erro da API (ex.: e-mail já cadastrado), se a pessoa corrige um campo e o próprio navegador barra o envio (ex.: e-mail sem "@"), a mensagem de erro antiga continua na tela, junto com o aviso do navegador. |
| Mudança proposta | Apagar a mensagem de erro do cadastro a cada tentativa de envio, inclusive quando o navegador barra o formulário. |
| ICs afetados | IC-01: `js/entrar.js` (formulário de cadastro) |
| Risco | Baixo. A validação e a API não mudam |
| Testes de regressão | Roteiro manual L1 (cadastro e entrada) |
| Documentação | Esta ficha |
| Decisão do CCB | **Aprovado** em 04/12/2026 (4 a 0), na reunião 3 |

### CR-15: Link "Entrar" do filtro de favoritas com filtros antigos

| Campo | Valor |
|---|---|
| Registrado em | 04/12/2026 |
| Solicitante | Gustavo Fernandes (teste completo do sistema depois do CR-11 ao CR-14) |
| Tipo · Prioridade · Tamanho | Corretiva · Baixa · P (menos de 1 h) |
| Descrição | Na busca, sem login, o filtro "Só as minhas favoritas" mostra um link "Entrar" que, depois do login, volta para a busca com as favoritas marcadas. O link é montado só quando a página abre (`js/busca.js`, função `configurarFavoritas`). Se a pessoa muda os filtros (ou usa "Limpar filtros") e depois clica nele, volta do login com os filtros **do início**, não com os que estava vendo. |
| Mudança proposta | Montar o link de novo a cada mudança de filtro, no mesmo ponto em que o endereço da página é atualizado. |
| ICs afetados | IC-01: `js/busca.js` |
| Risco | Baixo. Só o endereço de retorno do link muda |
| Testes de regressão | Roteiro manual F2, F4 e L1 |
| Documentação | Esta ficha |
| Decisão do CCB | **Aprovado** em 04/12/2026 (4 a 0), na reunião 4 |

### CR-16: Botão de favoritar escondido para empresa e admin

| Campo | Valor |
|---|---|
| Registrado em | 04/12/2026 |
| Solicitante | Gustavo Fernandes (teste completo do sistema, achado 5) |
| Tipo · Prioridade · Tamanho | Corretiva · Baixa · P (menos de 1 h) |
| Descrição | Logada como empresa ou admin, a pessoa vê o coração de favoritar nos cartões da busca e no perfil (no topo e na barra do celular), mas ao clicar recebe "Contas de empresa não podem favoritar empresas". O botão oferece uma ação que essas contas nunca podem fazer. |
| Mudança proposta | Não mostrar o botão de favoritar para contas de empresa e de admin. Sem login, o botão continua aparecendo (o clique convida a entrar na conta). |
| ICs afetados | IC-01: `js/nucleo.js` (cartões), `js/perfil.js` (perfil) |
| Risco | Baixo. A API não muda (ela já recusa o favorito dessas contas) |
| Testes de regressão | Roteiro manual F1 e P1 (como pessoa, empresa, admin e sem login) |
| Documentação | Esta ficha |
| Decisão do CCB | **Aprovado** em 04/12/2026 (4 a 0), na reunião 4 |

### CR-17: Nome da empresa no botão de favoritar

| Campo | Valor |
|---|---|
| Registrado em | 04/12/2026 |
| Solicitante | Gustavo Fernandes (teste completo do sistema, achado 8) |
| Tipo · Prioridade · Tamanho | Corretiva · Baixa · P (menos de 1 h) |
| Descrição | Na busca, todos os corações têm o mesmo nome para o leitor de tela ("Adicionar aos favoritos"). Quem usa leitor de tela ouve uma lista de botões iguais e não sabe de qual empresa é cada um (WCAG 2.4.6 e 4.1.2). |
| Mudança proposta | Incluir o nome da empresa no nome acessível do botão: "Adicionar Padaria Pão Quente aos favoritos" e "Remover Padaria Pão Quente dos favoritos". O que aparece na tela não muda. |
| ICs afetados | IC-01: `js/nucleo.js` (função que desenha o coração e cartões), `js/perfil.js`, `js/conta.js` |
| Risco | Baixo. Só o `aria-label` muda; o nome entra com `setAttribute`, como texto |
| Testes de regressão | Roteiro manual F1, P1, C1 e T1 |
| Documentação | Esta ficha e `docs/ihc/5-acessibilidade.md` (novo item A10) |
| Decisão do CCB | **Aprovado** em 04/12/2026 (4 a 0), na reunião 4 |

### CR-18: Comentário errado sobre a contagem de cliques

| Campo | Valor |
|---|---|
| Registrado em | 04/12/2026 |
| Solicitante | Gustavo Fernandes (teste completo do sistema, achado 9) |
| Tipo · Prioridade · Tamanho | Corretiva · Baixa · P (menos de 1 h) |
| Descrição | O comentário do painel Desempenho (`js/desempenho.js`) diz que "cada clique conta separado". O servidor (`MetricaService`) conta no máximo um clique por dia em cada contato (site, WhatsApp e ligar) para cada endereço de internet. Quem lê o código entende a regra errada. |
| Mudança proposta | Corrigir o comentário: cada endereço conta uma visita e até um clique em cada contato por dia, então a média de cliques por visita pode chegar a 3. |
| ICs afetados | IC-01: `js/desempenho.js` (só comentário) |
| Risco | Nenhum. O comportamento do site não muda |
| Testes de regressão | Roteiro manual D1 |
| Documentação | Esta ficha |
| Decisão do CCB | **Aprovado** em 04/12/2026 (4 a 0), na reunião 4 |

### CR-19: "Denunciar" de novo depois de recarregar

| Campo | Valor |
|---|---|
| Registrado em | 04/12/2026 |
| Solicitante | Gustavo Fernandes (teste completo do sistema, achado 6) |
| Tipo · Prioridade · Tamanho | Corretiva · Baixa · M (algumas horas) |
| Descrição | Depois de denunciar uma avaliação, se a pessoa recarrega o perfil, o botão "Denunciar" aparece de novo. Ao tentar de novo, o servidor recusa e o site mostra "Você já denunciou". Nada é gravado duas vezes, mas o botão sugere que a denúncia não foi feita. |
| Mudança proposta | A API passa a informar, para a pessoa logada, quais avaliações ela já denunciou, e o perfil mostra "Denunciada" no lugar do botão. |
| ICs afetados | IC-01: `js/perfil.js`; API: rota nova `GET /api/empresas/{empresaId}/avaliacoes/denunciadas-por-mim` (`DenunciaController`, `DenunciaService`, `DenunciaRepository`), com o teste novo `DenunciadasPorMimTest` (3 casos) |
| Risco | Médio. Mexe na API e nos testes perto da entrega |
| Testes de regressão | `mvn test` e roteiro manual P1 |
| Documentação | Esta ficha e a tabela de rotas do `README.md` |
| Proposta | Na reunião 4: adiar para a próxima versão (mexe na API e o efeito é só visual). Reaberto em 04/12/2026 pelo gerente de configuração, com a proposta de incluir na `v1.1.1`, porque ainda havia tempo antes da entrega |
| Decisão do CCB | **Adiado** em 04/12/2026 (4 a 0), na reunião 4. **Reaberto e aprovado** em 04/12/2026 (4 a 0), na reunião 5, para a `v1.1.1` |

### CR-20: Editar o próprio nome

| Campo | Valor |
|---|---|
| Registrado em | 04/12/2026 |
| Solicitante | Gustavo Fernandes (teste completo do sistema, achado 7) |
| Tipo · Prioridade · Tamanho | Perfectiva · Baixa · M (algumas horas) |
| Descrição | Em "Minha conta", a pessoa troca o e-mail e a senha, mas não o nome. Quem digitou o nome errado no cadastro não tem como corrigir. |
| Mudança proposta | Rota nova na API para a pessoa trocar o próprio nome, com validação e testes, e o campo em "Minha conta". |
| ICs afetados | IC-01: `conta.html`, `css/conta.css`, `js/conta.js`; API: rota nova `PUT /api/conta/nome` (`ContaController`, `ContaService`, `TrocaNomeDTO`), só para conta de pessoa e com as mesmas regras de nome do cadastro; testes novos em `ContaServiceTest` (3 casos) e `TrocaNomeTest` (3 casos) |
| Risco | Médio. Mexe na API e nos testes perto da entrega |
| Testes de regressão | `mvn test` e roteiro manual C1 |
| Documentação | Esta ficha e a tabela de rotas do `README.md` |
| Proposta | Na reunião 4: adiar para a próxima versão. Reaberto em 04/12/2026 pelo gerente de configuração, com a proposta de incluir na `v1.1.1`, porque ainda havia tempo antes da entrega. O nome da empresa continua mudando só pelo anúncio ("Minha empresa") |
| Decisão do CCB | **Adiado** em 04/12/2026 (4 a 0), na reunião 4. **Reaberto e aprovado** em 04/12/2026 (4 a 0), na reunião 5, para a `v1.1.1` |

## 2.5 Ata das reuniões do CCB

Uma linha por reunião. A reunião pode ser presencial, por chamada ou por mensagem no grupo; nos dois últimos casos, o print da conversa fica em [`evidencias/`](evidencias/) (com nomes, telefones e fotos cobertos, porque o repositório é público).

| Nº | Data | Formato | Presentes | Pedidos avaliados | Decisões |
|---|---|---|---|---|---|
| 1 | 03/12/2026, 14:58 às 15:09 | Votação por mensagem no grupo do WhatsApp ([print](evidencias/ccb-1-votacao.jpg)) | Os 4 membros (quórum atingido) | CR-01 a CR-09 e a escolha do gerente de configuração | Unanimidade (4 a 0), como proposto: CR-01, CR-02, CR-03, CR-05 e CR-06 aprovados; CR-04 aprovado com a opção A; CR-07 (emergencial) confirmado; CR-08 e CR-09 adiados para a próxima versão; Gustavo Fernandes escolhido como gerente de configuração |
| 2 | 03/12/2026, 17:54 às 17:55 | Votação por mensagem no grupo do WhatsApp ([print](evidencias/ccb-2-votacao.jpg)) | Gustavo Fernandes (autor da proposta), João Victor Gonçalves e Filipi Vieira Giaconete (quórum de 3 atingido). Ausente: Samuel da Silva | CR-10 e a liberação da versão `v1.1.0` | 3 a 0, como proposto: CR-10 aprovado; versão `v1.1.0` aprovada para ser marcada depois da auditoria, com a `v1.0.0` como linha de base. CR-08 e CR-09 continuam adiados |
| 3 | 03/12/2026, 23:43, a 04/12/2026, 05:22 | Votação por mensagem no grupo do WhatsApp ([print](evidencias/ccb-3-votacao.jpg)) | Os 4 membros (quórum atingido): Gustavo Fernandes (autor da proposta), João Victor Gonçalves, Samuel da Silva e Filipi Vieira Giaconete | CR-11 a CR-14 (achados do teste completo do sistema) para a versão `v1.1.1` | 4 a 0, como proposto: CR-11, CR-12, CR-13 e CR-14 aprovados |
| 4 | 04/12/2026, 14:53 às 14:54 | Votação por mensagem no grupo do WhatsApp ([print](evidencias/ccb-4-votacao.jpg)) | Os 4 membros (quórum atingido): Gustavo Fernandes (autor da proposta), João Victor Gonçalves, Samuel da Silva e Filipi Vieira Giaconete | CR-15 a CR-20 (achados do teste completo depois do CR-11 ao CR-14) | 4 a 0, como proposto: CR-15, CR-16, CR-17 e CR-18 aprovados para a versão `v1.1.1`; CR-19 e CR-20 adiados para a próxima versão |
| 5 | 04/12/2026, 15:57 às 16:10 | Votação por mensagem no grupo do WhatsApp ([print](evidencias/ccb-5-votacao.jpg)) | Os 4 membros (quórum atingido): Gustavo Fernandes (autor da proposta), João Victor Gonçalves, Samuel da Silva e Filipi Vieira Giaconete | Reabertura do CR-19 e do CR-20, adiados na reunião 4 | 4 a 0, como proposto: CR-19 e CR-20 reabertos e aprovados para a versão `v1.1.1` |
