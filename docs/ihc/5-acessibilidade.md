# 5. Acessibilidade

O NexSite foi auditado contra os critérios de nível **A e AA da WCAG 2.1**, as diretrizes internacionais em que o e-MAG (Modelo de Acessibilidade em Governo Eletrônico) se baseia. Resultado: **a maior parte dos critérios é atendida**. Ficaram 8 pontos a corrigir, sendo os mais importantes o contraste do texto em âmbar e os campos de filtro sem rótulo. O contraste (A01, A05 e A06) já foi corrigido pelo pedido de mudança CR-01, e os rótulos e o foco (A02 e A07) pelo CR-02, e a estrutura das páginas (A03, A04 e A08) pelo CR-03. Depois, o A09 (rótulos genéricos nas buscas da Administração) foi melhorado pelo CR-10, e o A10 (corações de favoritar com o mesmo nome) pelo CR-17 (veja [docs/mcs](../mcs/2-pedidos-de-mudanca.md)).

## 5.1 Como foi feita a auditoria

| Verificação | Como |
|---|---|
| Teclado | Navegação só com Tab, Shift+Tab, Enter, Espaço e Esc no site rodando localmente |
| Contraste | Cálculo da razão de contraste da WCAG para cada par de cores definido no CSS (`frontend/css`) |
| Leitores de tela | Leitura do HTML e do JavaScript: rótulos, `alt`, papéis (`role`), atributos `aria-*` e regiões de aviso |
| Telas pequenas | Site aberto a 375 e 500 px de largura |

## 5.2 O que já existe no site

- **Idioma** declarado (`lang="pt-BR"`) nas 13 páginas, para o leitor de tela pronunciar em português.
- **Regiões da página:** `header`, `nav` (com `aria-label="Navegação principal"`), `main` e `footer` (o `main` está em todas as 13 páginas desde o CR-03); o item atual do menu tem `aria-current="page"`.
- **Botões de liga/desliga** com `aria-pressed`: favoritar, categorias do anúncio, 7 ou 30 dias, plano.
- **Nota em estrelas** com texto alternativo ("Nota 4,5 de 5"); cada estrela do formulário é um botão com rótulo ("4 estrelas: Muito bom").
- **Imagens:** fotos com `alt` descritivo ("Foto 2 de Padaria Pão Quente"); o logo nos cartões tem `alt` vazio porque o nome da empresa já está ao lado.
- **Mensagens de status** com `role="status"`/`aria-live="polite"` (salvo, removido, carregando) e erros de formulário com `role="alert"`.
- **Confirmações** num `<dialog>` modal nativo: o foco vai para a janela, Esc cancela e, ao fechar, o foco volta ao botão que a abriu.
- **Erros** sempre por texto, não só pela cor vermelha.
- **Preenchimento automático** (`autocomplete`) nos campos de e-mail, senha e nome (24 campos).
- **Layout responsivo**, sem rolagem horizontal a 375 px.

## 5.3 Contraste das cores

Mínimo exigido (AA): **4,5:1** para texto normal, **3:1** para texto grande e para bordas e ícones de componentes.

| Uso | Cores | Contraste | Resultado |
|---|---|---|---|
| Texto principal | `#14161F` sobre `#F1F2F6` | 16,1:1 | Atende |
| Texto secundário | `#5B5F6B` sobre branco | 6,4:1 | Atende |
| Links e botões | `#1F3A8F` e branco | 10,2:1 | Atende |
| Erro | `#B42318` sobre branco | 6,6:1 | Atende |
| Sucesso | `#1E7B45` sobre branco | 5,3:1 | Atende |
| Texto âmbar (nota "★ 4,5", tipo, "Novo", "Patrocinado", favorita) | `#8A5A00` sobre `#FEF0DB` / branco (antes `#D98F1F`: 2,4 a 2,7:1) | 5,3 a 5,9:1 | Atende (A01, corrigido pelo CR-01) |
| Texto de exemplo (placeholder) | `#6B7080` sobre branco (antes `#9498A3`: 2,9:1) | 4,9:1 | Atende (A05, corrigido pelo CR-01) |
| Borda dos campos | `#8A8F9C` sobre branco (antes `#DEE1E8`: 1,3:1) | 3,2:1 | Atende (A06, corrigido pelo CR-01) |
| Estrela cheia (ícone) | `#F2A93B` sobre branco | 2,0:1 | Aceitável: a nota também aparece em número ao lado |

## 5.4 Checklist WCAG 2.1 (A e AA)

| Critério | Nível | Situação | Observação |
|---|---|---|---|
| 1.1.1 Conteúdo não textual | A | Atende | Fotos, logos e estrelas com texto alternativo |
| 1.3.1 Informações e relações | A | Atende | Filtros com rótulo (A02, CR-02); `h1` em todas as páginas e `main` nas 13 (A03 e A08, CR-03) |
| 1.3.5 Identificar o propósito da entrada | AA | Atende | `autocomplete` nos campos pessoais |
| 1.4.1 Uso de cor | A | Atende | Erros e favoritos também têm texto ou símbolo |
| 1.4.3 Contraste (mínimo) | AA | Atende | A01 e A05 corrigidos pelo CR-01 |
| 1.4.4 Redimensionar texto | AA | Atende | Tamanhos relativos e layout responsivo |
| 1.4.10 Refluxo | AA | Atende | Sem rolagem horizontal a 375 px |
| 1.4.11 Contraste não textual | AA | Atende | Borda dos campos (A06) corrigida pelo CR-01 |
| 2.1.1 Teclado | A | Atende | Todos os controles são links, botões ou campos nativos |
| 2.1.2 Sem bloqueio do teclado | A | Atende | Esc e "Cancelar" fecham as janelas |
| 2.4.1 Ignorar blocos | A | Atende | Link "Pular para o conteúdo" no começo das 13 páginas, visível ao apertar Tab (A04, CR-03) |
| 2.4.2 Página com título | A | Atende | Ex.: "Buscar empresas \| NexSite"; o perfil usa o nome da empresa |
| 2.4.3 Ordem do foco | A | Atende | Cabeçalho → busca → destaques → categorias |
| 2.4.4 Finalidade do link (em contexto) | A | Atende | "Ver empresa" fica dentro do cartão com o nome |
| 2.4.6 Cabeçalhos e rótulos | AA | Atende | A02 corrigido pelo CR-02, A03 pelo CR-03, A09 (rótulos da Administração mais claros) pelo CR-10 e A10 (nome da empresa no botão de favoritar) pelo CR-17 |
| 2.4.7 Foco visível | AA | Atende | Links e botões mostram o contorno do navegador; a barra de busca ganhou contorno azul ao receber foco (A07, corrigido pelo CR-02) |
| 3.1.1 Idioma da página | A | Atende | `lang="pt-BR"` |
| 3.2.1 / 3.2.2 Em foco / Em entrada | A | Atende | Nada muda de página sozinho ao focar ou preencher |
| 3.3.1 Identificação do erro | A | Atende | Mensagem em texto e campo destacado |
| 3.3.2 Rótulos ou instruções | A | Atende | A02 corrigido pelo CR-02 |
| 3.3.3 Sugestão de erro | AA | Atende | Ex.: "Tente novamente em 15 minutos" |
| 3.3.4 Prevenção de erros | AA | Atende | Confirmação antes de mudar plano, inativar ou excluir |
| 4.1.2 Nome, função, valor | A | Atende | `aria-pressed`, `aria-current`, `aria-label` (com o nome da empresa nos botões de favoritar desde o CR-17) |
| 4.1.3 Mensagens de status | AA | Atende | `role="status"` e `role="alert"` |

## 5.5 Problemas a corrigir

| Código | Problema | Critério | Gravidade | Correção sugerida |
|---|---|---|---|---|
| A01 | Texto âmbar com contraste de 2,4 a 2,7:1 | 1.4.3 | Alta | Usar `#8A5A00` (já usado no site) nos textos âmbar: 5,3:1 sobre o fundo da etiqueta **Resolvido (CR-01)** |
| A02 | Estado, cidade, preço mínimo e máximo (Busca e Filtros) e a caixa de busca do topo sem rótulo acessível | 1.3.1, 3.3.2 | Alta | `<label>` ligado ao campo ou `aria-label` ("Estado", "Preço mínimo"…) **Resolvido (CR-02)** |
| A03 | Busca e Entrar não têm título `h1` | 1.3.1, 2.4.6 | Média | Título principal em `h1` (pode ficar visualmente igual) **Resolvido (CR-03)** |
| A04 | Sem link "Pular para o conteúdo" | 2.4.1 | Média | Link escondido que aparece ao receber foco e leva ao `main` **Resolvido (CR-03)** |
| A05 | Texto de exemplo com contraste de 2,9:1 | 1.4.3 | Baixa | Escurecer para `#6B7080` ou mais **Resolvido (CR-01)** |
| A06 | Borda dos campos com contraste de 1,3:1 | 1.4.11 | Média | Borda `#8A8F9C` (3,2:1) **Resolvido (CR-01)** |
| A07 | A caixa de busca não mostra foco | 2.4.7 | Média | Contorno na barra de busca quando o campo recebe foco (`:focus-within`) **Resolvido (CR-02)** |
| A08 | Início, Criar conta, Entrar e Filtros não marcam a região principal (`main`) | 1.3.1 | Média | Envolver o conteúdo principal em `<main>` (também é o destino do A04) **Resolvido (CR-03)** |
| A09 | As buscas da Administração têm rótulo, mas genérico ("Buscar empresa", "Buscar pessoa"): não diz que dá para buscar por e-mail ou CNPJ | 2.4.6 | Baixa | Rótulo que diz o que a busca aceita ("Buscar empresas por nome, e-mail ou CNPJ") **Resolvido (CR-10)** |
| A10 | Na busca, todos os corações de favoritar têm o mesmo nome para o leitor de tela ("Adicionar aos favoritos"), sem dizer de qual empresa são | 2.4.6, 4.1.2 | Baixa | Nome do botão com o nome da empresa ("Adicionar Padaria Pão Quente aos favoritos") **Resolvido (CR-17)** |

Os problemas A01 e A02 correspondem a P05 e P07 da [avaliação heurística](4-heuristicas-nielsen.md). Todos entram como pedidos de mudança na Gerência de Configuração.
