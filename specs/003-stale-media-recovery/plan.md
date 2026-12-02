# Plan 003 — Recuperação de mídia local ausente

- **Status:** Pronto e implementado
- **Spec:** [spec.md](./spec.md)

## Abordagem

No módulo `media`, detectar o estado inconsistente no endpoint de stream. Remover o `MediaAsset` obsoleto, persistir `REMOTE` e seguir o fluxo TDLib já existente para buscar o arquivo pela mensagem Telegram.

## Impacto

- Sem mudança em DTOs, contratos HTTP, schema ou migração.
- A recuperação usa o `TelegramClientPort` existente e continua respeitando acesso autorizado à mensagem.
- Se TDLib não puder abrir a mensagem, a resposta permanece erro de integração recuperável.

## Verificação

- Testes unitários do controller para fallback READY sem arquivo local.
- Testes unitários do serviço para descarte do ativo obsoleto e transição para REMOTE.
