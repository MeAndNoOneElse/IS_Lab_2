-- ============================================================================
-- ИНКРЕМЕНТАЛЬНАЯ МИГРАЦИЯ БД Lab 2 на существующую базу Lab 1
-- without data loss. Схема s465029, база studs, хост pg.
-- ============================================================================
SET search_path TO s465029;

-- ----------------------------------------------------------------------------
-- 1. Добавить колонки id и role в таблицу users (если их нет)
--    Текущая структура: username (PK), password, salt
-- ----------------------------------------------------------------------------
ALTER TABLE users ADD COLUMN IF NOT EXISTS id BIGINT;
ALTER TABLE users ADD COLUMN IF NOT EXISTS role VARCHAR(32) NOT NULL DEFAULT 'USER';

-- Заполнить id для существующих записей (если null)
UPDATE users SET id = nextval('book_creature_seq') WHERE id IS NULL;

-- Сделать id PRIMARY KEY (если ещё не есть)
-- Сначала удалим старый PK на username, если id теперь является уникальным
DO $$
BEGIN
    IF EXISTS (
        SELECT 1 FROM information_schema.table_constraints 
        WHERE table_name = 'users' AND constraint_type = 'PRIMARY KEY'
          AND constraint_name = 'users_pkey'
    ) THEN
        ALTER TABLE users DROP CONSTRAINT users_pkey;
    END IF;
END $$;

ALTER TABLE users ADD PRIMARY KEY (id);

-- Сделать username уникальным (не обязательно PK)
ALTER TABLE users ADD CONSTRAINT users_username_unique UNIQUE (username);

-- ----------------------------------------------------------------------------
-- 2. Таблица истории импорта
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS import_history (
    id BIGINT PRIMARY KEY DEFAULT nextval('book_creature_seq'),
    user_id BIGINT NOT NULL REFERENCES users(id),
    status VARCHAR(32) NOT NULL,
    imported_count INTEGER NOT NULL DEFAULT 0,
    filename VARCHAR(255) NOT NULL,
    error_message TEXT,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_import_history_created ON import_history(created_at);
CREATE INDEX IF NOT EXISTS idx_import_history_user ON import_history(user_id);

-- ----------------------------------------------------------------------------
-- 3. Добавить колонку version для оптимистической блокировки (@Version)
-- ----------------------------------------------------------------------------
ALTER TABLE book_creature ADD COLUMN IF NOT EXISTS version BIGINT NOT NULL DEFAULT 0;

-- ----------------------------------------------------------------------------
-- 4. PL/pgSQL-функции специальных операций
-- ----------------------------------------------------------------------------
CREATE OR REPLACE FUNCTION sum_attack_level()
RETURNS BIGINT
LANGUAGE plpgsql
AS $$
DECLARE total BIGINT;
BEGIN
    SELECT COALESCE(SUM(attack_level), 0) INTO total FROM s465029.book_creature;
    RETURN total;
END;
$$;

CREATE OR REPLACE FUNCTION find_by_name_substring(p_substring VARCHAR)
RETURNS TABLE (
    id BIGINT,
    name VARCHAR,
    age INTEGER,
    creature_type VARCHAR,
    attack_level INTEGER
)
LANGUAGE plpgsql
AS $$
BEGIN
    RETURN QUERY
    SELECT bc.id, bc.name, bc.age, bc.creature_type, bc.attack_level
    FROM s465029.book_creature bc
    WHERE bc.name LIKE p_substring || '%';
END;
$$;

CREATE OR REPLACE FUNCTION unique_attack_levels()
RETURNS TABLE (attack_level INTEGER)
LANGUAGE plpgsql
AS $$
BEGIN
    RETURN QUERY
    SELECT DISTINCT bc.attack_level
    FROM s465029.book_creature bc
    ORDER BY bc.attack_level;
END;
$$;

CREATE OR REPLACE FUNCTION swap_rings(p_id1 BIGINT, p_id2 BIGINT)
RETURNS VOID
LANGUAGE plpgsql
AS $$
DECLARE r1 BIGINT; r2 BIGINT;
BEGIN
    SELECT ring_id INTO r1 FROM s465029.book_creature WHERE id = p_id1;
    SELECT ring_id INTO r2 FROM s465029.book_creature WHERE id = p_id2;
    UPDATE s465029.book_creature SET ring_id = r2 WHERE id = p_id1;
    UPDATE s465029.book_creature SET ring_id = r1 WHERE id = p_id2;
END;
$$;

CREATE OR REPLACE FUNCTION destroy_elf_cities()
RETURNS INTEGER
LANGUAGE plpgsql
AS $$
DECLARE cnt INTEGER;
BEGIN
    SELECT COUNT(*) INTO cnt FROM s465029.magic_city WHERE governor = 'ELF';
    DELETE FROM s465029.magic_city WHERE governor = 'ELF';
    RETURN cnt;
END;
$$;

-- ----------------------------------------------------------------------------
-- 4. Создать администратора admin/admin (если не существует)
--    Пароль — bcrypt-хеш для "admin", подходящий под существующую структуру users
-- ----------------------------------------------------------------------------
-- Вставляем только если пользователя с username='admin' ещё нет
INSERT INTO users (id, username, password, role)
SELECT nextval('book_creature_seq'), 'admin',
       '$2a$10$96ejNSINmmIoGt5Nng1xyuV2T9uriVLAiw.3fphUy0.reRgJTzTnS',
       'ADMIN'
WHERE NOT EXISTS (SELECT 1 FROM users WHERE username = 'admin');

-- ============================================================================
-- Конец скрипта миграции
-- ============================================================================
