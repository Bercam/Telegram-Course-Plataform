# ADR 0004 — MVP local-first sem autenticação própria

- **Status:** Aceito com restrição
- **Data:** 2026-11-26

## Contexto

O primeiro uso é pessoal e local. Um sistema de login, usuários e autorização adicionaria complexidade sem atender a um requisito atual.

## Decisão

Não implementar autenticação de aplicação no MVP. O backend deve escutar apenas em `127.0.0.1`, com CORS restrito à origem local. A autenticação Telegram é independente e obrigatória para a integração.

## Consequências

**Positivas**
- Menos fricção no primeiro uso.
- Menos código e estado de autenticação.
- Foco nas funcionalidades essenciais.

**Restrições**
- Não expor o backend à LAN ou internet.
- Não fazer port-forwarding.
- Não usar em ambiente multiusuário.
- Antes de habilitar acesso remoto, implementar autenticação, autorização, TLS, proteção contra CSRF e gestão segura de sessão.
