# 3. Prototipação e apresentação visual

O NexSite foi representado em três níveis de fidelidade. Cada nível responde a uma pergunta diferente:

| Nível | Pergunta que responde | O que mostra | Arquivos |
|---|---|---|---|
| Baixa | O que vai em cada tela e onde? | Esboço à mão livre: blocos, ordem dos elementos, anotações | [`prototipos/baixa/`](prototipos/baixa/) |
| Média | Como fica a organização real, com textos reais? | Wireframe em tons de cinza: grade, tamanhos, rótulos e estados, sem cores da marca | [`prototipos/media/`](prototipos/media/) |
| Alta | Como o usuário vê o produto final? | Telas do site funcionando, com cores, tipografia e dados de teste fictícios | [`prototipos/alta/`](prototipos/alta/) |

## 3.1 Baixa fidelidade: esboços

Foco na **estrutura**: a busca no centro da página inicial, os filtros à esquerda na busca e os botões de contato sempre visíveis no perfil. As anotações em vermelho registram as decisões.

| Início | Busca |
|---|---|
| ![Esboço da página inicial](prototipos/baixa/1-inicio.svg) | ![Esboço da busca](prototipos/baixa/2-busca.svg) |

| Perfil da empresa | Perfil no celular |
|---|---|
| ![Esboço do perfil](prototipos/baixa/3-perfil.svg) | ![Esboço do perfil no celular](prototipos/baixa/4-celular-perfil.svg) |

## 3.2 Média fidelidade: wireframes

Foco na **organização e nos textos**: rótulos definitivos, estados (filtro de cidade desabilitado até escolher o estado, categoria principal marcada, CNPJ bloqueado) e a hierarquia de botões (ação principal escura, secundária com contorno).

| Início | Busca com filtros |
|---|---|
| ![Wireframe da página inicial](prototipos/media/1-inicio.svg) | ![Wireframe da busca](prototipos/media/2-busca.svg) |

| Perfil da empresa | Editar minha empresa |
|---|---|
| ![Wireframe do perfil](prototipos/media/3-perfil.svg) | ![Wireframe da edição](prototipos/media/4-editar-empresa.svg) |

## 3.3 Alta fidelidade: telas finais

Telas do site rodando, com os dados fictícios do banco de teste. No computador, a 1280 × 800; no celular, a 500 px de largura.

### Identidade visual

| Elemento | Escolha |
|---|---|
| Cor principal (cobalto) | `#1F3A8F`: botões principais, links, item ativo |
| Cor de destaque (âmbar) | `#F2A93B`: estrelas, favoritos, selo de destaque. Textos em âmbar usam o tom escuro `#8A5A00`, para ter contraste (CR-01) |
| Texto e fundo | `#14161F` sobre `#F1F2F6` e cartões brancos |
| Texto secundário | `#5B5F6B` |
| Estados | Sucesso `#1E7B45`, erro `#B42318` |
| Tipografia | Títulos com serifa; texto sem serifa, 14 a 16 px |
| Formas | Cartões com cantos arredondados e borda clara; botões com 6 a 8 px de raio |

### Computador

| Início | Busca |
|---|---|
| ![Início](prototipos/alta/pc-inicio.png) | ![Busca](prototipos/alta/pc-busca.png) |

| Perfil da empresa | Entrar |
|---|---|
| ![Perfil](prototipos/alta/pc-perfil.png) | ![Entrar](prototipos/alta/pc-login.png) |

| Criar conta | Minha conta (pessoa) |
|---|---|
| ![Criar conta](prototipos/alta/pc-cadastro.png) | ![Minha conta](prototipos/alta/pc-conta.png) |

| Editar minha empresa | Desempenho |
|---|---|
| ![Editar minha empresa](prototipos/alta/pc-editar.png) | ![Desempenho](prototipos/alta/pc-desempenho.png) |

| Administração |  |
|---|---|
| ![Administração](prototipos/alta/pc-admin.png) |  |

### Celular

| Início | Busca | Filtros | Perfil |
|---|---|---|---|
| ![Início no celular](prototipos/alta/cel-inicio.png) | ![Busca no celular](prototipos/alta/cel-busca.png) | ![Filtros no celular](prototipos/alta/cel-filtros.png) | ![Perfil no celular](prototipos/alta/cel-perfil.png) |

## 3.4 O que mudou entre os níveis

| Decisão | Baixa | Média | Alta |
|---|---|---|---|
| Contato no perfil | Três botões na coluna lateral | Botões com hierarquia (Site e WhatsApp cheios, Ligar com contorno) | No celular, os botões ficam presos no rodapé da tela |
| Filtros na busca | Coluna fixa à esquerda | Grupos com títulos e cidade dependente do estado | No celular viram uma tela própria, com o botão "Ver N empresas" |
| Cartão da empresa | Nome, nota, cidade e preço | + descrição curta e botão de favoritar | + logo, selo "Patrocinado" e coração que muda na hora |
| Categorias da empresa | Uma categoria | De 1 a 3, a primeira é a principal | Aviso explicando a categoria principal |
