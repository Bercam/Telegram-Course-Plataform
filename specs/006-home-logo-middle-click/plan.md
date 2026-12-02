# Plan 006 — Abrir Home pelo clique do meio na logo

- **Status:** Implementado; build de produção passou.
- **Spec:** [spec.md](./spec.md)

## Abordagem

Trocar o contêiner `div` clicável da marca por um link semântico `a` com o mesmo `routerLink="/courses"`. O navegador já abre links em uma nova aba no clique do botão do meio.

## Impacto

- Apenas o template do cabeçalho.
- Sem mudança de rota, API, persistência ou estilo visual.
- A navegação pelo clique normal permanece responsabilidade do Angular Router.

## Verificação

- Build de produção do frontend.
- Confirmar no template que a marca é um `a` com destino `/courses`.
