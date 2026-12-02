# Relatório de Validação — Clique do meio na logo

- **Data:** 2026-12-02
- **Escopo:** AC-001 a AC-003 da spec 006.

## Implementação

- Marca do cabeçalho usa link semântico `a` com `routerLink="/courses"` e rótulo acessível.
- Clique comum mantém navegação Angular na aba atual; clique do meio usa o comportamento nativo do navegador para abrir a URL em uma nova aba.

## Verificações

| Check | Método | Resultado |
|---|---|---|
| Build de produção do frontend | `npm run build` (em `frontend/`) | PASS |
| Revisão do template | Inspeção de `header.component.ts` | PASS |
| Teste manual de mouse | Não executado | NOT VERIFIED |

## Veredito

**PASS WITH ACCEPTED LIMITATIONS** — estrutura semântica e build validados; clique físico não foi testado nesta sessão.
