-- Migração V3: Campos de controle de cache LRU e download offline em media_asset
ALTER TABLE media_asset ADD COLUMN IF NOT EXISTS last_accessed_at TIMESTAMPTZ DEFAULT CURRENT_TIMESTAMP;
ALTER TABLE media_asset ADD COLUMN IF NOT EXISTS is_offline BOOLEAN NOT NULL DEFAULT FALSE;

CREATE INDEX IF NOT EXISTS idx_media_asset_last_accessed ON media_asset (last_accessed_at);
CREATE INDEX IF NOT EXISTS idx_media_asset_is_offline ON media_asset (is_offline);
