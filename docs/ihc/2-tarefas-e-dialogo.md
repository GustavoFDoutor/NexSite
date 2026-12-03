# 2. Modelagem de tarefas e projeto de diálogo

As tarefas foram modeladas por **Análise Hierárquica de Tarefas (HTA)**: cada objetivo é quebrado em subtarefas, e o *plano* diz em que ordem elas acontecem. Em seguida, o **projeto de diálogo** mostra como o usuário navega entre as telas e como o sistema responde a cada ação.

## 2.1 Tarefas principais

| Código | Tarefa | Perfil | Frequência | Telas |
|---|---|---|---|---|
| T1 | Encontrar e contatar uma empresa | Visitante, Pessoa | Alta | Início, Busca, Filtros, Perfil |
| T2 | Avaliar uma empresa | Pessoa | Média | Perfil |
| T3 | Anunciar a empresa | Empresa | Uma vez | Cadastro |
| T4 | Atualizar o anúncio e ver o desempenho | Empresa | Média | Editar minha empresa, Desempenho |
| T5 | Moderar uma denúncia | Administrador | Recorrente | Administração |

## 2.2 Hierarquia das tarefas (HTA)

### T1. Encontrar e contatar uma empresa

```mermaid
flowchart TD
    T1["0. Encontrar e contatar uma empresa"]
    T1 --> A["1. Iniciar a busca"]
    T1 --> B["2. Refinar os resultados"]
    T1 --> C["3. Comparar e escolher"]
    T1 --> D["4. Entrar em contato"]
    A --> A1["1.1 Digitar o que procura"]
    A --> A2["1.2 Ou tocar em uma categoria"]
    B --> B1["2.1 Filtrar por categoria, tipo, nota, estado, cidade e preço"]
    B --> B2["2.2 Ordenar: recentes, melhores, nome, menor preço"]
    C --> C1["3.1 Ler nota, cidade e preço no cartão"]
    C --> C2["3.2 Abrir o perfil"]
    D --> D1["4.1 Visitar o site"]
    D --> D2["4.2 Chamar no WhatsApp"]
    D --> D3["4.3 Ligar"]
```

**Plano 0:** fazer 1; fazer 2 se houver resultados demais; repetir 3 até escolher; fazer 4 por um dos canais.
**Plano 1:** fazer 1.1 **ou** 1.2. **Plano 2:** 2.1 e 2.2 em qualquer ordem, quantas vezes quiser.

### T2. Avaliar uma empresa

```mermaid
flowchart TD
    T2["0. Avaliar uma empresa"]
    T2 --> E["1. Entrar na conta"]
    T2 --> F["2. Abrir o perfil da empresa"]
    T2 --> G["3. Dar a nota"]
    T2 --> H["4. Escrever o comentário (opcional)"]
    T2 --> I["5. Enviar e conferir"]
    E --> E1["1.1 Informar e-mail e senha"]
    G --> G1["3.1 Tocar na estrela de 1 a 5"]
    G --> G2["3.2 Conferir o rótulo: Ruim ... Excelente"]
    I --> I1["5.1 Ver 'Avaliação salva!'"]
    I --> I2["5.2 Ver a nova média no topo"]
```

**Plano 0:** 1 só se ainda não estiver logado; depois 2, 3, 4 (opcional) e 5. Se já avaliou antes, o mesmo formulário vira "Atualizar avaliação", e também é possível excluir.

### T3. Anunciar a empresa

```mermaid
flowchart TD
    T3["0. Anunciar a empresa"]
    T3 --> J["1. Escolher 'Quero divulgar minha empresa'"]
    T3 --> K["2. Preencher os dados da empresa"]
    T3 --> L["3. Preencher os dados de acesso"]
    T3 --> M["4. Criar a conta"]
    K --> K1["2.1 Nome e CNPJ"]
    K --> K2["2.2 Categorias: de 1 a 3, a primeira é a principal"]
    K --> K3["2.3 Tipo, estado e cidade"]
    K --> K4["2.4 Faixa de preço, site, telefone e descrição (opcionais)"]
    L --> L1["3.1 E-mail"]
    L --> L2["3.2 Senha e confirmação"]
    M --> M1["4.1 Corrigir os campos marcados em vermelho, se houver"]
    M --> M2["4.2 Seguir para 'Editar minha empresa'"]
```

**Plano 0:** 1, 2, 3 e 4 em sequência. **Plano 4:** se o sistema recusar (CNPJ inválido, e-mail já usado), fazer 4.1 e repetir 4.

### T4. Atualizar o anúncio e ver o desempenho

```mermaid
flowchart TD
    T4["0. Cuidar do anúncio"]
    T4 --> N["1. Editar os dados"]
    T4 --> O["2. Gerenciar logo e fotos"]
    T4 --> P["3. Escolher o plano"]
    T4 --> Q["4. Ver o desempenho"]
    N --> N1["1.1 Mudar o que precisar (o CNPJ não muda)"]
    N --> N2["1.2 Salvar e ver 'Alterações salvas!'"]
    O --> O1["2.1 Enviar o logo"]
    O --> O2["2.2 Adicionar até 6 fotos ou remover"]
    Q --> Q1["4.1 Escolher 7 ou 30 dias"]
    Q --> Q2["4.2 Ler visitas, cliques e cliques por visita"]
```

**Plano 0:** qualquer subtarefa, em qualquer ordem, quando a empresa quiser.

### T5. Moderar uma denúncia

```mermaid
flowchart TD
    T5["0. Moderar uma denúncia"]
    T5 --> R["1. Ver o resumo"]
    T5 --> S["2. Abrir a aba Denúncias"]
    T5 --> U["3. Decidir"]
    U --> U1["3.1 Empresa: remover foto ou logo, suspender a conta ou encerrar sem mudar nada"]
    U --> U2["3.2 Avaliação: ocultar ou manter"]
    U --> U3["3.3 Confirmar na tela de confirmação"]
```

**Plano 0:** 1, 2, 3. **Plano 3:** 3.1 ou 3.2 conforme o tipo da denúncia, sempre seguido de 3.3.

## 2.3 Projeto de diálogo

### Mapa de navegação

O cabeçalho muda conforme o perfil. No celular, uma barra inferior dá acesso a Início, Buscar, Favoritas e Conta (ou Entrar).

```mermaid
flowchart LR
    inicio(["Início"]) --> busca["Busca"]
    inicio --> perfil["Perfil da empresa"]
    busca <--> filtros["Filtros (celular)"]
    busca --> perfil
    inicio --> login["Entrar"]
    inicio --> cadastro["Criar conta"]
    login --> cadastro
    cadastro -->|pessoa| inicio
    cadastro -->|empresa| editar["Editar minha empresa"]
    login -->|pessoa ou empresa| inicio
    login -->|admin| admin["Administração"]
    perfil -.->|favoritar ou avaliar sem conta| login
    login -.->|volta para a página de origem| perfil
    inicio -->|pessoa| conta["Minha conta"]
    conta --> perfil
    editar <--> desempenho["Desempenho"]
    editar --> perfil
    admin --> perfil
```

Páginas de apoio, acessíveis pelo rodapé ou por endereço inválido: Termos de uso, Privacidade e a página 404, que oferece a busca.

### Diálogo do formulário de avaliação

```mermaid
stateDiagram-v2
    [*] --> SemNota
    SemNota --> ComNota: toca numa estrela
    ComNota --> ComNota: troca a nota ou escreve
    ComNota --> Enviando: Enviar avaliação
    Enviando --> Salva: resposta OK
    Enviando --> Erro: falha ou sem conexão
    Erro --> ComNota: corrige e tenta de novo
    Salva --> ComNota: Atualizar avaliação
    Salva --> SemNota: Excluir (após confirmação)
```

### Como o sistema responde

| Ação do usuário | Resposta do sistema | Princípio |
|---|---|---|
| Envia um formulário | O botão vira "Entrando…" ou "Criando conta…" e fica travado até a resposta | Retorno imediato, evitar envio duplo |
| O servidor demora mais de 6 s | Aviso de que o servidor está ligando e é só aguardar | Visibilidade do estado |
| Preenche um campo errado | Mensagem no próprio formulário e o campo fica em vermelho | Erro perto da causa |
| Faz uma ação que apaga ou suspende | Tela de confirmação com título, explicação e os botões "Cancelar" e a ação nomeada ("Excluir avaliação") | Prevenção de erro |
| Favorita ou desfavorita | O coração muda na hora (♡ / ♥) e o rótulo acessível também | Retorno imediato |
| Salva alterações | "Alterações salvas!" com link "Ver como ficou no perfil público" | Fechamento do diálogo |
| Erra a senha 5 vezes | "Muitas tentativas de login. Tente novamente em 15 minutos." | Mensagem clara, com o que fazer |
| Fica sem internet | Mensagem simples de sem conexão | Visibilidade do estado |
| Abre um endereço que não existe | Página 404 com busca e link para o início | Recuperação de erro |

### Estilo do diálogo

- **Linguagem:** português simples, sem termos técnicos ("Chamar no WhatsApp", "Faixa de preço", "No NexSite desde").
- **Tom:** direto e cordial ("Avaliação salva! Obrigado por ajudar outras pessoas.").
- **Iniciativa:** o usuário conduz; o sistema só interrompe para confirmar ações que apagam, suspendem ou mudam o plano.
- **Sem janelas do navegador:** os avisos e confirmações são do próprio site, com o mesmo visual, no lugar de `alert()` e `confirm()`. O último `alert()`, num caso raro (falha ao abrir o perfil da própria empresa pelo cabeçalho), registrado como problema P08 na [avaliação heurística](4-heuristicas-nielsen.md), foi trocado pelo aviso do site no pedido de mudança CR-05.
