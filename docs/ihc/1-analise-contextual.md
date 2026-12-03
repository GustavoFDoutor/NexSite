# 1. Análise contextual e modelo de usuário

O NexSite é uma vitrine de descoberta: pequenos negócios se anunciam e as pessoas encontram, comparam, favoritam e avaliam empresas que ainda não conheciam. Este documento descreve **quem usa**, **onde e como usa**, e o que cada perfil precisa conseguir fazer.

## 1.1 O problema e o contexto

| Aspecto | Descrição |
|---|---|
| Problema | Pequenos negócios ficam invisíveis na internet: as pessoas só encontram o que já sabem procurar pelo nome. |
| Proposta | Um catálogo organizado por categoria, cidade, faixa de preço e nota, onde a busca começa pelo *tipo* de coisa e não pelo nome da empresa. |
| Onde é usado | Principalmente no celular (em casa, no transporte, na rua) e também no computador (a empresa editando o anúncio, o administrador moderando). |
| Conexão | Internet móvel instável é comum. O site precisa avisar quando está sem conexão ou quando o servidor demora para responder. |
| Frequência | Pessoa: uso ocasional, quando precisa de algo. Empresa: entra de vez em quando para editar e ver o desempenho. Administrador: uso recorrente, para moderar. |
| Restrições | Sem instalar aplicativo (site que funciona como app no celular), sem cadastro para só olhar, interface em português do Brasil, valores em reais (R$). |

## 1.2 Perfis de usuário

| Perfil | Quem é | Objetivo principal | Conhecimento de tecnologia | O que pode fazer |
|---|---|---|---|---|
| Visitante | Qualquer pessoa, sem conta | Encontrar e conhecer empresas | Variado, do básico ao avançado | Buscar, filtrar, ordenar, ver perfis, entrar em contato (Site, WhatsApp, Ligar) |
| Pessoa | Visitante que criou conta | Guardar e opinar sobre empresas | Variado | Tudo do visitante + favoritar, avaliar (nota de 1 a 5 e comentário), denunciar, gerenciar a conta |
| Empresa | Dono ou responsável por um pequeno negócio | Ser encontrado por novos clientes | Básico a médio, pouco tempo disponível | Criar e editar o anúncio, enviar logo e fotos, escolher o plano, ver visitas e cliques |
| Administrador | Equipe do NexSite | Manter o conteúdo confiável | Avançado | Ver números do site, analisar denúncias, ocultar avaliações, suspender contas, mudar planos |

## 1.3 Personas

As personas abaixo são **fictícias**. Elas resumem os perfis em pessoas concretas, para orientar as decisões de interface.

### Marina, 27 anos: quem procura

- **Contexto:** analista administrativa em Goiânia. Usa o celular para quase tudo e raramente liga o computador em casa.
- **Objetivo:** achar uma padaria artesanal ou um curso perto de casa, comparando preço e opinião de outras pessoas.
- **Frustrações:** buscas que só mostram as mesmas grandes empresas; sites que obrigam a criar conta para ver o preço.
- **O que o NexSite precisa oferecer:** busca por categoria e cidade sem login; nota e faixa de preço visíveis já na lista; contato pelo WhatsApp com um toque.

### Seu Antônio, 52 anos: quem anuncia

- **Contexto:** dono de uma pequena oficina mecânica. Usa o WhatsApp todos os dias, mas tem pouca experiência com formulários na internet.
- **Objetivo:** aparecer para clientes novos do bairro sem pagar caro com anúncios.
- **Frustrações:** cadastros longos, termos técnicos, não saber se o anúncio "está funcionando".
- **O que o NexSite precisa oferecer:** cadastro em uma tela com explicações curtas; mensagens de erro claras no próprio campo; uma página de desempenho simples (visitas e cliques).

### Lucas, 31 anos: quem modera

- **Contexto:** faz parte da equipe do NexSite e usa o computador no trabalho.
- **Objetivo:** analisar denúncias rápido e com segurança, sem apagar nada por engano.
- **Frustrações:** ações que não podem ser desfeitas; telas que misturam informação de várias empresas.
- **O que o NexSite precisa oferecer:** resumo com o que está pendente; confirmação antes de ações sérias; possibilidade de desfazer quase tudo.

## 1.4 Cenários de uso

1. **Descobrir uma padaria (Marina, no celular).** Marina abre o site, toca em "Alimentação", filtra por Goiânia e ordena por "Mais bem avaliadas". Abre a primeira empresa, vê a faixa de preço e as avaliações e toca em "Chamar no WhatsApp".
2. **Anunciar a oficina (Seu Antônio, no computador do filho).** Ele escolhe "Quero divulgar minha empresa", preenche nome, CNPJ, categoria, cidade e telefone. Erra o CNPJ, vê a mensagem no próprio campo, corrige e cria a conta. Uma semana depois abre "Desempenho" e vê quantas pessoas visitaram o perfil e clicaram no WhatsApp.
3. **Moderar uma denúncia (Lucas).** O resumo mostra "1 denúncia para analisar". Lucas abre a aba Denúncias, lê o motivo, remove o logo impróprio e encerra as denúncias.

## 1.5 Requisitos de interação que saem desta análise

| Requisito | Origem | Como foi atendido |
|---|---|---|
| Funcionar bem no celular, como um aplicativo | Marina, contexto de uso | Layout responsivo, barra de navegação inferior, filtros em tela cheia |
| Ver empresas sem criar conta | Marina | Busca, filtros e perfis são públicos |
| Contato em um toque | Marina | Botões Site, WhatsApp e Ligar fixos no perfil, no celular |
| Formulários curtos e erros no próprio campo | Seu Antônio | Mensagens dentro do formulário, campo com erro em vermelho, sem janelas de alerta |
| Retorno sobre o anúncio | Seu Antônio | Página Desempenho com visitas e cliques de 7 ou 30 dias |
| Ações sérias com confirmação e desfazer | Lucas | Tela de confirmação própria; suspensão, ocultação e planos podem ser revertidos |
| Avisar quando a conexão ou o servidor falham | Contexto (internet móvel) | Mensagem de sem conexão e aviso de servidor ligando após 6 segundos |
