# 4. Avaliação heurística (Nielsen)

O site foi inspecionado tela por tela contra as **10 heurísticas de usabilidade de Jakob Nielsen**. Para cada heurística há como o NexSite a aplica e, quando foi o caso, o problema encontrado. Os problemas recebem a gravidade da escala de Nielsen e viram pedidos de mudança na Gerência de Configuração (MCS).

**Método:** inspeção do site rodando localmente com dados de teste, nos perfis visitante, pessoa, empresa e administrador, no computador (1280 × 800) e no celular (375 a 500 px), mais a leitura do código do front-end para confirmar o comportamento.

**Escala de gravidade:** 0 = não é problema · 1 = cosmético · 2 = pequeno · 3 = grande · 4 = catástrofe.

## 4.1 Como o NexSite aplica cada heurística

| # | Heurística | Como o NexSite aplica | Problemas |
|---|---|---|---|
| H1 | Visibilidade do estado do sistema | Botões viram "Entrando…" e "Criando conta…"; aviso de servidor ligando após 6 s; "Carregando…" nas listas; contador "15 empresas encontradas"; contador de caracteres (0/1000); aba e página atuais destacadas | P01 |
| H2 | Correspondência entre o sistema e o mundo real | Português do dia a dia ("Chamar no WhatsApp", "Faixa de preço"); valores em R$; estados e cidades do IBGE; estrelas de 1 a 5 com rótulos (Ruim a Excelente) | P01 |
| H3 | Controle e liberdade do usuário | "Cancelar" em toda confirmação; "Limpar filtros"; favorito desfeito com um toque; avaliação pode ser atualizada ou excluída; conta inativada volta ao entrar de novo; o admin pode desfazer quase tudo | P02 |
| H4 | Consistência e padrões | Mesmo cabeçalho e cartões em todas as páginas; botão principal sempre escuro e secundário com contorno; barra inferior no celular como nos aplicativos | P03, P08 |
| H5 | Prevenção de erros | Confirmação antes de excluir, inativar, suspender ou trocar plano; CNPJ conferido pelos dígitos verificadores; senha digitada duas vezes; cidade só depois do estado; limites de tamanho nos campos; CNPJ não editável | — |
| H6 | Reconhecimento em vez de memorização | Categorias com ícone e contagem; filtros visíveis ao lado dos resultados; a busca digitada continua na caixa; "Sua avaliação" mostra o que a pessoa já escreveu; "Minha conta" lista favoritas e avaliações | P04 |
| H7 | Flexibilidade e eficiência de uso | Busca no topo de todas as páginas; Enter envia; filtros e ordem ficam no endereço (`?q=`, `?ordem=`, `?p=`), então dá para salvar ou compartilhar a busca; "Lembrar de mim" no login | — |
| H8 | Estética e design minimalista | Cartões só com nome, categoria, nota, cidade e preço; detalhes ficam no perfil; uma ação principal por tela | P05 |
| H9 | Ajudar a reconhecer, diagnosticar e corrigir erros | Mensagem dentro do formulário e campo em vermelho; "E-mail ou senha incorretos"; "Muitas tentativas… tente em 15 minutos"; aviso de sem conexão; página 404 com busca | — |
| H10 | Ajuda e documentação | Textos de apoio nos campos ("Escolha até 3. A primeira é a principal"; "Cada pessoa conta uma vez por dia"); Termos de uso e Privacidade no rodapé | P06 |

## 4.2 Problemas encontrados

| Código | Heurística | Problema | Onde | Gravidade | Correção sugerida |
|---|---|---|---|---|---|
| P01 | H1, H2 | A "Taxa de contato" passa de 100% (no teste: "300%, 3 cliques a cada 1 visita"), porque cada pessoa conta uma visita por dia, mas cada clique conta separado. A empresa pode achar que o número está errado. | Desempenho | 2 | Contar pessoas que clicaram (uma por dia), ou trocar o texto para "cliques por visita" sem porcentagem **Resolvido (CR-04)** |
| P02 | H3 | As abas da Administração não acompanham os botões Voltar e Avançar do navegador: o endereço muda (`#denuncias`), mas voltar não troca a aba. | Administração | 1 | Trocar de aba também quando o endereço mudar (evento `hashchange`) **Resolvido (CR-05)** |
| P03 | H4 | O mesmo botão tem dois nomes: "Conhecer empresa" no início e "Ver empresa" na busca. | Início, Busca | 1 | Usar um nome só nas duas páginas **Resolvido (CR-05)** |
| P04 | H6 | No celular, os filtros ficam em outra tela; ao voltar para a lista, não há resumo de quais filtros estão ativos além do número de resultados. | Busca (celular) | 1 | Mostrar os filtros ativos como etiquetas removíveis acima da lista |
| P05 | H8 | Textos em âmbar escuro sobre fundo claro (nota "★ 4,5", etiqueta do tipo, "Novo", "Patrocinado") têm contraste baixo (cerca de 2,4:1) e ficam apagados. | Cartões, Perfil, Início | 3 | Escurecer o âmbar dos textos (veja a [auditoria de acessibilidade](5-acessibilidade.md), A01) **Resolvido (CR-01)** |
| P06 | H10 | Não há uma página de ajuda ou perguntas frequentes (por exemplo: como funcionam os planos, o que é a categoria principal, como a nota é calculada). | Todo o site | 1 | Página "Ajuda" curta, com link no rodapé |
| P07 | H4 | Os filtros de estado, cidade e preço e a caixa de busca do topo não têm rótulo para leitores de tela, só o texto de exemplo. | Busca, Filtros, cabeçalho | 3 | Rótulos associados aos campos (veja A02) **Resolvido (CR-02)** |
| P08 | H4 | Resta um `alert()` do navegador, fora do padrão visual do site, quando falha a abertura do perfil da própria empresa pelo cabeçalho. | Cabeçalho (empresa) | 1 | Usar o aviso do próprio site (`mostrarAviso`) **Resolvido (CR-05)** |

## 4.3 Resumo

| Gravidade | Quantidade | Problemas |
|---|---|---|
| 3 (grande) | 2 | P05, P07 |
| 2 (pequeno) | 1 | P01 |
| 1 (cosmético) | 5 | P02, P03, P04, P06, P08 |

Nenhum problema impede as tarefas principais (T1 a T5). Os dois de gravidade 3 afetam principalmente quem tem baixa visão ou usa leitor de tela e são tratados também na [auditoria de acessibilidade](5-acessibilidade.md).
