-- ============================================================================
-- ИНКРЕМЕНТАЛЬНАЯ МИГРАЦИЯ БД: добавление сущностей Lab 2 без потери данных
-- Применять к существующей базе данных Lab 1 (схема s465029, база studs)
-- Все конструкции используют IF NOT EXISTS / IF NOT EXISTS — безопасно
-- запускать повторно, существующие данные не удаляются.
-- ============================================================================
SET search_path TO s465029;

-- ----------------------------------------------------------------------------
-- 1. Последовательности для автогенерации id (если ещё не созданы)
-- ----------------------------------------------------------------------------
CREATE SEQUENCE IF NOT EXISTS book_creature_seq START WITH 1 INCREMENT BY 1;
CREATE SEQUENCE IF NOT EXISTS coordinates_seq START WITH 1 INCREMENT BY 1;
CREATE SEQUENCE IF NOT EXISTS magic_city_seq START WITH 1 INCREMENT BY 1;
CREATE SEQUENCE IF NOT EXISTS ring_seq START WITH 1 INCREMENT BY 1;

-- ----------------------------------------------------------------------------
-- 2. Таблица пользователей (система ролей ADMIN / USER)
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS users (
    id BIGINT PRIMARY KEY DEFAULT nextval('book_creature_seq'),
    username VARCHAR(255) NOT NULL UNIQUE,
    password VARCHAR(255) NOT NULL,
    role VARCHAR(32) NOT NULL DEFAULT 'USER'
);

-- ----------------------------------------------------------------------------
-- 3. Таблица истории импорта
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
-- 4. PL/pgSQL-функции специальных операций (уровень БД, вызываются из сервиса)
-- ----------------------------------------------------------------------------

-- 1. Сумма значений поля attackLevel для всех объектов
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

-- 2. Массив объектов, имя которых начинается с заданной подстроки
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

-- 3. Массив уникальных значений поля attackLevel по всем объектам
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

-- 4. Обмен кольцами между двумя персонажами (указать id персонажей)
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

-- 5. Уничтожить города эльфов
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

-- ============================================================================
-- После запуска скрипта:
--   1. Перезапустите приложение — DataInitializer создаст пользователя admin/admin
--   2. Убедитесь, что application.properties указывает на правильную БД
-- ============================================================================
