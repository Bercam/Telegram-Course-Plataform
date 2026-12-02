# Spec 003 — Recuperação de mídia local ausente

- **Status:** Aprovado pelo pedido de correção do usuário
- **Tipo:** Correção de confiabilidade do player

## Objetivo

Permitir reprodução e recuperação quando o banco registra a mídia como `READY`, mas o arquivo indicado pelo `storage_key` não existe no storage configurado.

## Critérios de aceite

- **AC-001:** Ao pedir o stream para uma aula `READY` cujo ativo ou arquivo local não existe, remover o registro local obsoleto, atualizar a aula para `REMOTE` e tentar obter o arquivo via TDLib usando os dados da mensagem.
- **AC-002:** Quando o arquivo local existe, preservar o streaming local atual.
- **AC-003:** Se a recuperação via TDLib falhar, retornar erro de integração já tratado pelo backend, sem alegar que o vídeo está pronto.

## Fora de escopo

Alterações de schema, endpoints públicos, integração Telegram ou player Angular.
