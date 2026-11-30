-- V2: Suporte a Módulos, Tópicos e HashTags de Sumário
ALTER TABLE lesson ADD COLUMN IF NOT EXISTS module_title VARCHAR(255);
ALTER TABLE lesson ADD COLUMN IF NOT EXISTS topic_title VARCHAR(255);
ALTER TABLE lesson ADD COLUMN IF NOT EXISTS hashtag VARCHAR(100);

CREATE INDEX IF NOT EXISTS idx_lesson_course_module ON lesson (course_id, module_title);
CREATE INDEX IF NOT EXISTS idx_lesson_hashtag ON lesson (course_id, hashtag);
