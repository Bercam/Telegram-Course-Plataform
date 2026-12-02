# Spec 004 — Carregamento do vídeo remoto

- **Status:** Aprovado pelo pedido de correção do usuário
- **Tipo:** Correção de confiabilidade do player

## Objetivo

Permitir que a rota de stream leia a origem Telegram da aula remota sem falhar ao acessar relações JPA já destacadas da sessão.

## Evidência inicial

- `GET /api/v1/lessons/14545/stream` retornou HTTP 500 para uma aula `REMOTE`.
- O controlador acessa `lesson.course.telegramSource` após buscar a aula por `findById`; ambas as relações são `LAZY` e `spring.jpa.open-in-view` está desativado.

## Critérios de aceite

- **AC-001:** O stream de aula remota consegue obter `chatId`, `messageId` e `fileId` sem depender de sessão JPA aberta.
- **AC-002:** A requisição encaminha os identificadores corretos ao adaptador TDLib.
- **AC-003:** O caminho de mídia `READY` local e o contrato HTTP permanecem inalterados.

## Fora de escopo

Alterações de schema, endpoint público, protocolo TDLib ou estratégia de armazenamento.
