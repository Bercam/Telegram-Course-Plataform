# Modelo de Dados

## 1. Diagrama ER

```mermaid
erDiagram
    TELEGRAM_SOURCE ||--|| COURSE : represents
    COURSE ||--o{ LESSON : contains
    LESSON ||--o| MEDIA_ASSET : references
    LESSON ||--o| LESSON_PROGRESS : tracks
    COURSE ||--o| COURSE_PROGRESS : aggregates

    TELEGRAM_SOURCE {
      bigint id PK
      bigint chat_id UK
      varchar chat_title
      bigint last_synced_message_id
      varchar sync_status
      timestamptz last_synced_at
      timestamptz created_at
      timestamptz updated_at
    }

    COURSE {
      bigint id PK
      bigint telegram_source_id FK
      varchar title
      text description
      varchar cover_path
      boolean active
      timestamptz created_at
      timestamptz updated_at
    }

    LESSON {
      bigint id PK
      bigint course_id FK
      bigint telegram_message_id
      varchar title
      text description
      integer position
      integer duration_seconds
      bigint telegram_file_id
      varchar media_status
      timestamptz message_date
      timestamptz created_at
      timestamptz updated_at
    }

    MEDIA_ASSET {
      bigint id PK
      bigint lesson_id FK
      varchar storage_key UK
      varchar mime_type
      bigint size_bytes
      varchar download_status
      timestamptz downloaded_at
    }

    LESSON_PROGRESS {
      bigint id PK
      bigint lesson_id FK
      integer position_seconds
      boolean completed
      bigint revision
      timestamptz last_watched_at
      timestamptz updated_at
    }

    COURSE_PROGRESS {
      bigint id PK
      bigint course_id FK
      bigint last_lesson_id FK
      integer completed_lessons
      numeric progress_percentage
      timestamptz updated_at
    }
```

## 2. Premissa single-user

O MVP é pessoal e local. Portanto, não criar tabela `users` nem propagar `userId` por toda a modelagem sem necessidade.

`LessonProgress` e `CourseProgress` são únicos por aula/curso no banco local. Se o produto evoluir para multiusuário, será necessário introduzir `User` e migrar constraints para `(user_id, lesson_id)` e `(user_id, course_id)`.

## 3. Entidades

### TelegramSource

Representa o chat externo selecionado.

| Campo | Tipo | Regra |
|---|---|---|
| id | BIGINT | PK |
| chat_id | BIGINT | NOT NULL, UNIQUE |
| chat_title | VARCHAR(255) | NOT NULL |
| chat_type | VARCHAR(40) | NOT NULL |
| last_synced_message_id | BIGINT | cursor, nullable |
| sync_status | VARCHAR(30) | NOT NULL |
| last_synced_at | TIMESTAMPTZ | nullable |
| created_at / updated_at | TIMESTAMPTZ | NOT NULL |

Estados de sincronização: `PENDING`, `SYNCING`, `COMPLETED`, `FAILED`, `PAUSED`.

### Course

Um chat adicionado à biblioteca.

- `telegram_source_id`: FK única para impedir dois cursos para a mesma origem no MVP.
- `title`: inicialmente derivado de `chat_title`.
- `description`: opcional.
- `cover_path`: opcional; não bloquear o MVP por ausência de capa.
- `active`: remoção lógica da biblioteca.

### Lesson

Uma mensagem Telegram com vídeo elegível.

- `telegram_message_id` é o identificador externo da mensagem.
- Constraint única `(course_id, telegram_message_id)`.
- `position` é a posição de exibição; inicialmente derivada da ordenação cronológica.
- `duration_seconds` deve ser positiva quando disponível.
- `telegram_file_id` é metadado operacional da TDLib, não chave estável.
- `media_status`: `REMOTE`, `QUEUED`, `DOWNLOADING`, `READY`, `FAILED`, `RESTRICTED`.

### MediaAsset

Representa a cópia local/cache de um arquivo.

- `storage_key` é um caminho relativo gerado pela aplicação.
- Não persistir caminho absoluto dependente da máquina.
- `size_bytes`, `mime_type`, `download_status` e `downloaded_at`.
- Não armazenar mídia binária no PostgreSQL.

### LessonProgress

- Uma linha por aula no MVP.
- `position_seconds` inteiro não negativo.
- `completed` derivado da regra de conclusão.
- `revision` incrementado a cada atualização para controle otimista.
- `last_watched_at` e `updated_at`.

### CourseProgress

É uma projeção/cache derivada de `LessonProgress` e do total de aulas.

- Pode ser recalculada a qualquer momento.
- Não deve ser a única fonte para decidir qual aula retomar.
- `last_lesson_id` registra a última aula acessada.
- `completed_lessons` e `progress_percentage` devem ser atualizados na mesma operação lógica ou recalculados.

## 4. Constraints e índices

```sql
ALTER TABLE lesson
    ADD CONSTRAINT uk_lesson_source_message
    UNIQUE (course_id, telegram_message_id);

ALTER TABLE lesson_progress
    ADD CONSTRAINT uk_lesson_progress_lesson
    UNIQUE (lesson_id);

CREATE INDEX idx_lesson_course_position
    ON lesson (course_id, position);

CREATE INDEX idx_lesson_course_message_date
    ON lesson (course_id, message_date);

CREATE INDEX idx_telegram_source_sync
    ON telegram_source (sync_status, updated_at);

CREATE INDEX idx_lesson_media_status
    ON lesson (media_status);
```

Constraints devem ser criadas via Flyway, não manualmente em produção.

## 5. Migrações

- `V1__create_telegram_source.sql`
- `V2__create_course_and_lesson.sql`
- `V3__create_media_asset.sql`
- `V4__create_progress.sql`
- `V5__add_constraints_and_indexes.sql`

Os nomes são uma sugestão; consolidar migrações iniciais se ainda não houver dados persistidos.

## 6. Regras de integridade

- Não excluir mensagens ou arquivos do Telegram ao remover curso.
- Remover curso deve desativar/remover somente dados locais associados, com confirmação.
- Ao remover curso, progresso e aulas locais podem ser removidos em cascata após confirmação.
- Não remover arquivo compartilhado por mais de uma referência sem verificar referências.
- `position_seconds` não pode exceder `duration_seconds` quando a duração é conhecida.
- Não persistir `fileId` TDLib como única forma de recuperar mídia.
