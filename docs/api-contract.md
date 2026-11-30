# Contrato REST — MVP

Base path: `/api/v1`  
Formato: JSON UTF-8.  
Datas: ISO-8601 UTC.  
Erros: `application/problem+json` (RFC 9457).

## 1. Telegram

### Estado de conexão

`GET /telegram/connection`

Resposta:

```json
{
  "status": "READY",
  "phoneNumberHint": "***1234"
}
```

Estados possíveis: `NOT_AUTHENTICATED`, `WAITING_PHONE`, `WAITING_CODE`, `WAITING_PASSWORD`, `READY`, `ERROR`.

### Iniciar autenticação

`POST /telegram/connection`

```json
{
  "phoneNumber": "+5511999999999"
}
```

Resposta `202 Accepted`:

```json
{
  "status": "WAITING_CODE"
}
```

### Enviar código

`POST /telegram/connection/code`

```json
{
  "code": "12345"
}
```

### Enviar senha 2FA

`POST /telegram/connection/password`

```json
{
  "password": "secret"
}
```

A senha/código nunca deve ser logada ou persistida pela aplicação. A TDLib gerencia o fluxo de autorização.

### Listar chats

`GET /telegram/chats?cursor=...`

Resposta:

```json
{
  "items": [
    {
      "chatId": 123456789,
      "title": "Java Avançado",
      "type": "SUPERGROUP",
      "isAlreadyAdded": false
    }
  ],
  "nextCursor": null
}
```

A implementação deve carregar chats em páginas e respeitar a semântica de `loadChats`/updates da TDLib.

## 2. Cursos

### Listar biblioteca

`GET /courses`

Resposta:

```json
{
  "items": [
    {
      "id": 1,
      "title": "Java Avançado",
      "coverUrl": null,
      "lessonCount": 42,
      "completedLessons": 8,
      "progressPercentage": 19.05,
      "syncStatus": "COMPLETED",
      "continueLesson": {
        "id": 15,
        "title": "Streams e Collectors",
        "positionSeconds": 620
      }
    }
  ]
}
```

### Adicionar curso

`POST /courses`

```json
{
  "telegramChatId": 123456789
}
```

Resposta `202 Accepted`:

```json
{
  "id": 1,
  "title": "Java Avançado",
  "syncStatus": "PENDING"
}
```

Retornar `409 Conflict` se o chat já estiver adicionado.

### Detalhar curso

`GET /courses/{courseId}`

### Remover curso

`DELETE /courses/{courseId}`

Remoção local; não afeta o chat original no Telegram. Deve exigir confirmação na interface.

### Sincronizar curso

`POST /courses/{courseId}/sync`

Resposta `202 Accepted` com estado da execução.

## 3. Aulas

### Listar aulas

`GET /courses/{courseId}/lessons?cursor=...&size=50`

Ordenação padrão: `position ASC`.

```json
{
  "items": [
    {
      "id": 15,
      "title": "Streams e Collectors",
      "durationSeconds": 1800,
      "position": 15,
      "mediaStatus": "REMOTE",
      "completed": false,
      "progressPercentage": 34.44
    }
  ],
  "nextCursor": null
}
```

### Detalhar aula

`GET /lessons/{lessonId}`

### Resolver próxima aula

`GET /courses/{courseId}/continue`

Retorna a aula recomendada para retomar conforme as regras do produto; `204 No Content` se o curso não tiver aulas.

## 4. Progresso

### Consultar progresso

`GET /lessons/{lessonId}/progress`

### Atualizar progresso

`PUT /lessons/{lessonId}/progress`

```json
{
  "positionSeconds": 620,
  "durationSeconds": 1800,
  "clientSequence": 38
}
```

Resposta:

```json
{
  "lessonId": 15,
  "positionSeconds": 620,
  "completed": false,
  "progressPercentage": 34.44,
  "updatedAt": "2026-11-26T12:30:00Z",
  "revision": 12
}
```

`clientSequence` permite descartar atualizações atrasadas do mesmo cliente. A API deve validar a duração contra metadados confiáveis do servidor; o valor do cliente é informativo.

## 5. Mídia

### Estado da mídia

`GET /lessons/{lessonId}/media`

Resposta:

```json
{
  "status": "READY",
  "streamUrl": "/api/v1/lessons/15/stream",
  "mimeType": "video/mp4",
  "sizeBytes": 734003200
}
```

Estados: `REMOTE`, `QUEUED`, `DOWNLOADING`, `READY`, `FAILED`, `RESTRICTED`.

### Stream

`GET /lessons/{lessonId}/stream`

- Suportar `Range: bytes=...`.
- Responder `206 Partial Content` quando houver Range válido.
- Responder `Accept-Ranges: bytes`, `Content-Range`, `Content-Length` e `Content-Type`.
- Responder `416 Range Not Satisfiable` para range inválido.
- Não retornar caminho físico do arquivo.
- Não abrir stream se o arquivo ainda não estiver pronto; retornar `409` ou `202` com estado documentado.

## 6. Sincronização

`GET /courses/{courseId}/sync-status`

Resposta:

```json
{
  "status": "SYNCING",
  "messagesScanned": 120,
  "lessonsImported": 36,
  "lastSyncedAt": null,
  "error": null
}
```

## 7. Convenções

- DTOs dedicados; nunca serializar entidades JPA.
- Validação de entrada com Bean Validation.
- Paginação em listas potencialmente extensas.
- `404` para recurso inexistente; `409` para conflito de estado/duplicidade; `422` para regra de negócio inválida; `503` para dependência externa indisponível.
- Endpoints de autenticação Telegram não devem registrar payloads.
- Documentar contratos efetivos no OpenAPI durante implementação.
