# NexSite: Interação Humano-Computador (IHC)

Documentação de usabilidade e acessibilidade do NexSite, na ordem em que o projeto de interface foi pensado: de quem usa até a avaliação do que foi construído.

| Parte | Documento | Conteúdo |
|---|---|---|
| 1 | [Análise contextual e modelo de usuário](1-analise-contextual.md) | Problema e contexto de uso, perfis de usuário, personas, cenários e os requisitos de interação que saem deles |
| 2 | [Modelagem de tarefas e projeto de diálogo](2-tarefas-e-dialogo.md) | Análise hierárquica das 5 tarefas principais, mapa de navegação, diagrama de estados da avaliação e como o sistema responde a cada ação |
| 3 | [Prototipação e apresentação visual](3-prototipos.md) | Esboços (baixa), wireframes (média) e telas finais no computador e no celular (alta), identidade visual e o que mudou entre os níveis |
| 4 | [Heurísticas de Nielsen](4-heuristicas-nielsen.md) | Como o site aplica as 10 heurísticas e 8 problemas encontrados, com gravidade e correção sugerida |
| 5 | [Acessibilidade](5-acessibilidade.md) | Auditoria pela WCAG 2.1 (A e AA): o que já existe, contraste das cores, checklist e 8 problemas a corrigir |

## Como os documentos se ligam

```mermaid
flowchart LR
    A["1. Usuários e contexto"] --> B["2. Tarefas e diálogo"]
    B --> C["3. Protótipos"]
    C --> D["Site construído"]
    D --> E["4. Avaliação heurística"]
    D --> F["5. Auditoria de acessibilidade"]
    E --> G["Pedidos de mudança (MCS)"]
    F --> G
```

Os problemas encontrados nas partes 4 e 5 (códigos P01 a P08 e A01 a A08) são a origem dos pedidos de mudança registrados na Gerência de Configuração.
