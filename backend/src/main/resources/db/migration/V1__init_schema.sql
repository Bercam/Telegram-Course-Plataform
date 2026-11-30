-- ====================================================================
-- Baseline Schema Migration: Telegram Course Platform
-- Based on docs/data-model.md
-- ====================================================================

-- 1. Tabela: telegram_source (origem de grupos/canais autorizados)
CREATE TABLE telegram_source (
    id BIGSERIAL PRIMARY KEY,
    chat_id BIGINT NOT NULL,
    chat_title VARCHAR(255) NOT NULL,
    chat_type VARCHAR(40) NOT NULL,
    last_synced_message_id BIGINT,
    sync_status VARCHAR(30) NOT NULL DEFAULT 'PENDING',
    last_synced_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_telegram_source_chat_id UNIQUE (chat_id)
);

CREATE INDEX idx_telegram_source_sync ON telegram_source (sync_status, updated_at);

-- 2. Tabela: course (curso local adicionado a partir de um chat)
CREATE TABLE course (
    id BIGSERIAL PRIMARY KEY,
    telegram_source_id BIGINT NOT NULL,
    title VARCHAR(255) NOT NULL,
    description TEXT,
    cover_path VARCHAR(500),
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_course_telegram_source UNIQUE (telegram_source_id),
    CONSTRAINT fk_course_telegram_source FOREIGN KEY (telegram_source_id) REFERENCES telegram_source (id) ON DELETE CASCADE
);

CREATE INDEX idx_course_active ON course (active);

-- 3. Tabela: lesson (aula associada a mensagem de vídeo)
CREATE TABLE lesson (
    id BIGSERIAL PRIMARY KEY,
    course_id BIGINT NOT NULL,
    telegram_message_id BIGINT NOT NULL,
    title VARCHAR(255) NOT NULL,
    description TEXT,
    position INTEGER NOT NULL DEFAULT 0,
    duration_seconds INTEGER NOT NULL DEFAULT 0,
    telegram_file_id BIGINT,
    media_status VARCHAR(30) NOT NULL DEFAULT 'REMOTE',
    message_date TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_lesson_course_message UNIQUE (course_id, telegram_message_id),
    CONSTRAINT fk_lesson_course FOREIGN KEY (course_id) REFERENCES course (id) ON DELETE CASCADE
);

CREATE INDEX idx_lesson_course_position ON lesson (course_id, position);
CREATE INDEX idx_lesson_course_message_date ON lesson (course_id, message_date);
CREATE INDEX idx_lesson_media_status ON lesson (media_status);

-- 4. Tabela: media_asset (cópia local / cache do arquivo de mídia)
CREATE TABLE media_asset (
    id BIGSERIAL PRIMARY KEY,
    lesson_id BIGINT NOT NULL,
    storage_key VARCHAR(500) NOT NULL,
    mime_type VARCHAR(100),
    size_bytes BIGINT NOT NULL DEFAULT 0,
    download_status VARCHAR(30) NOT NULL DEFAULT 'READY',
    downloaded_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_media_asset_storage_key UNIQUE (storage_key),
    CONSTRAINT uk_media_asset_lesson UNIQUE (lesson_id),
    CONSTRAINT fk_media_asset_lesson FOREIGN KEY (lesson_id) REFERENCES lesson (id) ON DELETE CASCADE
);

-- 5. Tabela: lesson_progress (rastreamento de progresso por aula no MVP single-user)
CREATE TABLE lesson_progress (
    id BIGSERIAL PRIMARY KEY,
    lesson_id BIGINT NOT NULL,
    position_seconds INTEGER NOT NULL DEFAULT 0,
    completed BOOLEAN NOT NULL DEFAULT FALSE,
    revision BIGINT NOT NULL DEFAULT 1,
    last_watched_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_lesson_progress_lesson UNIQUE (lesson_id),
    CONSTRAINT fk_lesson_progress_lesson FOREIGN KEY (lesson_id) REFERENCES lesson (id) ON DELETE CASCADE
);

-- 6. Tabela: course_progress (projeção agregada de progresso do curso)
CREATE TABLE course_progress (
    id BIGSERIAL PRIMARY KEY,
    course_id BIGINT NOT NULL,
    last_lesson_id BIGINT,
    completed_lessons INTEGER NOT NULL DEFAULT 0,
    progress_percentage NUMERIC(5, 2) NOT NULL DEFAULT 0.00,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_course_progress_course UNIQUE (course_id),
    CONSTRAINT fk_course_progress_course FOREIGN KEY (course_id) REFERENCES course (id) ON DELETE CASCADE,
    CONSTRAINT fk_course_progress_last_lesson FOREIGN KEY (last_lesson_id) REFERENCES lesson (id) ON DELETE SET NULL
);
