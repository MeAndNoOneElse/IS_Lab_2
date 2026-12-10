-- ============================================================================
-- СКРИПТ МИГРАЦИИ БД: Информационная система «Книжные существа» (Lab 2)
-- ============================================================================
-- Назначение: перенос текущей базы данных с сервера разработки на другой сервер.
-- Схема: s465029
-- База: studs
-- 
-- Содержит:
--   1. Создание схемы
--   2. Последовательности (с текущими значениями)
--   3. Таблицы (CREATE TABLE + индексы + ограничения + FK)
--   4. Данные (INSERT для всех таблиц)
--   5. PL/pgSQL-функции (специальные операции)
-- ============================================================================

-- ------------------------------------------------------------
-- 1. Схема
-- ------------------------------------------------------------
-- Выполнять от имени пользователя, у которого есть права на создание схемы.
-- На целевом сервере возможно потребуется сменить имя схемы / пользователя.
CREATE SCHEMA IF NOT EXISTS s465029;
SET search_path TO s465029;

-- ------------------------------------------------------------
-- 2. Последовательности (автогенерация id)
-- ------------------------------------------------------------
-- last_value取ные из текущей БД (на момент создания миграции):
--   book_creature_seq = 26, coordinates_seq = 19, magic_city_seq = 1, ring_seq = 2
CREATE SEQUENCE IF NOT EXISTS book_creature_seq START WITH 27 INCREMENT BY 1;
CREATE SEQUENCE IF NOT EXISTS coordinates_seq START WITH 20 INCREMENT BY 1;
CREATE SEQUENCE IF NOT EXISTS magic_city_seq START WITH 2 INCREMENT BY 1;
CREATE SEQUENCE IF NOT EXISTS ring_seq START WITH 3 INCREMENT BY 1;

-- ------------------------------------------------------------
-- 3. Таблица coordinates (1:1 с BookCreature)
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS coordinates (
    id BIGINT PRIMARY KEY DEFAULT nextval('coordinates_seq'),
    x BIGINT NOT NULL,
    y BIGINT NOT NULL
);

-- ------------------------------------------------------------
-- 4. Таблица ring (ссылка от BookCreature, может быть null)
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS ring (
    id BIGINT PRIMARY KEY DEFAULT nextval('ring_seq'),
    name VARCHAR(255) NOT NULL,
    power BIGINT,
    CONSTRAINT ring_name_not_empty CHECK (length(trim(name)) > 0),
    CONSTRAINT ring_power_positive CHECK (power IS NULL OR power > 0)
);

-- ------------------------------------------------------------
-- 5. Таблица magic_city (ссылка от BookCreature, может быть null)
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS magic_city (
    id BIGINT PRIMARY KEY DEFAULT nextval('magic_city_seq'),
    name VARCHAR(255) NOT NULL,
    area DOUBLE PRECISION NOT NULL,
    population BIGINT NOT NULL,
    establishment_date TIMESTAMP WITHOUT TIME ZONE,
    governor VARCHAR(32) NOT NULL,
    capital BOOLEAN NOT NULL,
    population_density DOUBLE PRECISION NOT NULL,
    CONSTRAINT magic_city_name_not_empty CHECK (length(trim(name)) > 0),
    CONSTRAINT magic_city_area_positive CHECK (area > 0),
    CONSTRAINT magic_city_population_positive CHECK (population > 0),
    CONSTRAINT magic_city_governor_valid CHECK (governor IN ('HOBBIT','ELF','HUMAN','GOLLUM')),
    CONSTRAINT magic_city_density_positive CHECK (population_density > 0)
);

-- ------------------------------------------------------------
-- 6. Таблица users (администратор / юзер)
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS users (
    id BIGINT PRIMARY KEY DEFAULT nextval('book_creature_seq'),
    username VARCHAR(255) NOT NULL UNIQUE,
    password VARCHAR(255) NOT NULL,
    role VARCHAR(32) NOT NULL DEFAULT 'USER'
);

-- ------------------------------------------------------------
-- 7. Таблица book_creature (основная сущность)
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS book_creature (
    id BIGINT PRIMARY KEY DEFAULT nextval('book_creature_seq'),
    name VARCHAR(255) NOT NULL,
    coordinates_id BIGINT NOT NULL UNIQUE,
    creation_date TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    age INTEGER NOT NULL,
    creature_type VARCHAR(32),
    creature_location_id BIGINT,
    attack_level INTEGER NOT NULL,
    defense_level DOUBLE PRECISION,
    ring_id BIGINT,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT book_creature_name_not_empty CHECK (length(trim(name)) > 0),
    CONSTRAINT book_creature_age_positive CHECK (age > 0),
    CONSTRAINT book_creature_creature_type_valid CHECK (creature_type IS NULL OR creature_type IN ('HOBBIT','ELF','HUMAN','GOLLUM')),
    CONSTRAINT book_creature_attack_level_positive CHECK (attack_level > 0),
    CONSTRAINT book_creature_defense_level_positive CHECK (defense_level IS NULL OR defense_level > 0),
    CONSTRAINT fk_book_creature_coordinates FOREIGN KEY (coordinates_id) REFERENCES coordinates(id),
    CONSTRAINT fk_book_creature_location FOREIGN KEY (creature_location_id) REFERENCES magic_city(id) ON DELETE SET NULL,
    CONSTRAINT fk_book_creature_ring FOREIGN KEY (ring_id) REFERENCES ring(id) ON DELETE SET NULL
);

-- ------------------------------------------------------------
-- 8. Таблица import_history (история импорта)
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS import_history (
    id BIGINT PRIMARY KEY DEFAULT nextval('book_creature_seq'),
    user_id BIGINT NOT NULL,
    status VARCHAR(32) NOT NULL,
    imported_count INTEGER NOT NULL DEFAULT 0,
    filename VARCHAR(255) NOT NULL,
    error_message TEXT,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT import_history_user_id_fkey FOREIGN KEY (user_id) REFERENCES users(id)
);

-- ------------------------------------------------------------
-- 9. Индексы (для ускорения фильтрации, сортировки и JOIN'ов)
-- ------------------------------------------------------------
CREATE INDEX IF NOT EXISTS idx_book_creature_name ON book_creature(name);
CREATE INDEX IF NOT EXISTS idx_book_creature_creature_type ON book_creature(creature_type);
CREATE INDEX IF NOT EXISTS idx_book_creature_location ON book_creature(creature_location_id);
CREATE INDEX IF NOT EXISTS idx_book_creature_ring ON book_creature(ring_id);
CREATE INDEX IF NOT EXISTS idx_book_creature_attack_level ON book_creature(attack_level);
CREATE INDEX IF NOT EXISTS idx_book_creature_age ON book_creature(age);
CREATE INDEX IF NOT EXISTS idx_import_history_created ON import_history(created_at);
CREATE INDEX IF NOT EXISTS idx_import_history_user ON import_history(user_id);

-- ------------------------------------------------------------
-- 10. Данные: coordinates
-- ------------------------------------------------------------
INSERT INTO coordinates (id, x, y) VALUES
(1, 10, 20),
(2, 1, 1),
(3, 5, 15),
(4, 10, 20),
(5, 100, 200),
(6, 1, 1),
(7, 5, 5),
(8, 5, 5),
(9, 1, 1),
(10, 10, 20),
(11, 100, 200),
(12, 10, 20),
(13, 10, 20),
(14, 1, 1),
(15, 1, 1),
(16, 10, 20),
(17, 10, 20),
(18, 1, 1),
(19, 1, 1)
ON CONFLICT (id) DO NOTHING;

-- ------------------------------------------------------------
-- 11. Данные: ring
-- ------------------------------------------------------------
INSERT INTO ring (id, name, power) VALUES
(1, 'ффф', 1),
(2, 'цццц', 2)
ON CONFLICT (id) DO NOTHING;

-- ------------------------------------------------------------
-- 12. Данные: magic_city
-- ------------------------------------------------------------
INSERT INTO magic_city (id, name, area, population, establishment_date, governor, capital, population_density) VALUES
(1, 'TestUniqueCity', 100, 5000, NULL, 'ELF', false, 50)
ON CONFLICT (id) DO NOTHING;

-- ------------------------------------------------------------
-- 13. Данные: users
-- ------------------------------------------------------------
-- Пароли — bcrypt-хеши. admin/admin, testuser123/testuser123 и т.д.
INSERT INTO users (id, username, password, role) VALUES
(1, 'admin', '$2a$10$96ejNSINmmIoGt5Nng1xyuV2T9uriVLAiw.3fphUy0.reRgJTzTnS', 'ADMIN'),
(7, 'testuser123', '$2a$10$7dwin7B7HDcAXuQsKZF0cee0GSpVokVxa/YU7gGmHiLq4SnHrNQP2', 'USER'),
(8, 'testuser456', '$2a$10$CdibGqBd4eOCpTwY0O81PO4Qp4AHu094n.DduvE9NShhNnrQjw0aa', 'USER'),
(9, 'user', '$2a$10$So6gObx9jtvW9WNLsoqhXuD27X7GYTkjh0MJKs63U9j6iLQZB95Vu', 'USER'),
(23, '1', '$2a$10$6641ORhjgC6k0wCvhZCqze.sIAWJPmAiHqAx29Grktze.R8Orz5JK', 'USER')
ON CONFLICT (username) DO NOTHING;

-- ------------------------------------------------------------
-- 14. Данные: book_creature
-- ------------------------------------------------------------
INSERT INTO book_creature (id, name, coordinates_id, creation_date, age, creature_type, creature_location_id, attack_level, defense_level, ring_id) VALUES
(5, 'Тест Импорта', 3, '2026-12-06 00:00:00', 30, 'ELF', NULL, 40, 20, NULL),
(10, 'Эльфийская стражница', 5, '2026-12-06 00:00:00', 150, 'ELF', NULL, 80, 60, NULL),
(11, 'Голлум', 6, '2026-12-06 00:00:00', 500, 'GOLLUM', NULL, 5, 1, NULL),
(16, 'Хоббит-путешественник', 8, '2026-12-06 00:00:00', 33, 'HOBBIT', NULL, 10, NULL, NULL),
(18, 'Эльфийская стражница', 11, '2026-12-06 00:00:00', 150, 'ELF', NULL, 80, 60, NULL),
(2, 'Тестовое существо', 1, '2026-12-06 00:00:00', 25, 'HUMAN', NULL, 50, 30.5, NULL),
(4, 'Тест Импорта 2', 18, '2026-12-06 00:00:00', 10, 'HOBBIT', NULL, 10, NULL, 2),
(17, 'Кентавр', 13, '2026-12-06 00:00:00', 25, 'HUMAN', NULL, 50, 30.5, 1),
(26, 'TestUniqueCreature2', 19, '2026-12-08 00:00:00', 25, 'HOBBIT', NULL, 10, NULL, NULL),
(15, 'Голлум', 15, '2026-12-06 00:00:00', 500, 'GOLLUM', NULL, 5, 1, NULL),
(13, 'Хоббит-путешественник', 7, '2026-12-06 00:00:00', 33, 'HOBBIT', NULL, 10, NULL, NULL),
(12, 'Кентавр', 17, '2026-12-06 00:00:00', 25, 'HUMAN', NULL, 50, 30.5, NULL)
ON CONFLICT (id) DO NOTHING;

-- ------------------------------------------------------------
-- 15. Данные: import_history
-- ------------------------------------------------------------
INSERT INTO import_history (id, user_id, status, imported_count, filename, error_message, created_at) VALUES
(3, 1, 'SUCCESS', 1, 'test_import.json', NULL, '2026-12-06 14:32:33.949332'),
(6, 1, 'SUCCESS', 2, 'test_import2.json', NULL, '2026-12-06 14:35:20.83848'),
(14, 9, 'SUCCESS', 4, 'import_correct.json', NULL, '2026-12-06 15:49:56.252686'),
(19, 9, 'SUCCESS', 4, 'import_correct.json', NULL, '2026-12-06 15:50:42.040562'),
(20, 1, 'FAILED', 0, 'import_invalid_type_and_name.json', 'Ошибки валидации: Запись #1: имя не может быть пустым; Запись #1: недопустимый тип существа: DRAGON; Запись #2: недопустимый тип существа: UNKNOWN_TYPE; Запись #3: возраст должен быть больше 0; Запись #4: уровень атаки должен быть больше 0', '2026-12-06 16:12:41.375837'),
(21, 1, 'FAILED', 0, 'import_invalid_structure.json', 'Ошибка чтения файла: Cannot deserialize value of type `java.lang.Long` from String ""abc"": not a valid `java.lang.Long` value at [Source: (sun.nio.ch.ChannelInputStream); line: 16, column: 26] (through reference chain: java.util.ArrayList[2]->com.itmo.lab2.dto.ImportCreatureDto[""coordinates""]->com.itmo.lab2.dto.ImportCoordinatesDto[""x""])', '2026-12-06 16:13:17.318834'),
(22, 1, 'FAILED', 0, 'import_correct.json', 'Ошибки валидации: Запись #1: существо с именем ''Кентавр'' уже существует; Запись #2: существо с именем ''Эльфийская стражница'' уже существует; Запись #3: существо с именем ''Хоббит-путешественник'' уже существует; Запись #4: существо с именем ''Голлум'' уже существует', '2026-12-06 16:24:03.742703'),
(24, 1, 'FAILED', 0, 'import_invalid_structure.json', 'Ошибка чтения файла: Cannot deserialize value of type `java.lang.Long` from String ""abc"": not a valid `java.lang.Long` value at [Source: (sun.nio.ch.ChannelInputStream); line: 16, column: 26] (through reference chain: java.util.ArrayList[2]->com.itmo.lab2.dto.ImportCreatureDto[""coordinates""]->com.itmo.lab2.dto.ImportCoordinatesDto[""x""])', '2026-12-07 20:31:57.588021'),
(25, 1, 'FAILED', 0, 'import_invalid_structure.json', 'Ошибка чтения файла: Cannot deserialize value of type `java.lang.Long` from String ""abc"": not a valid `java.lang.Long` value at [Source: (sun.nio.ch.ChannelInputStream); line: 16, column: 26] (through reference chain: java.util.ArrayList[2]->com.itmo.lab2.dto.ImportCreatureDto[""coordinates""]->com.itmo.lab2.dto.ImportCoordinatesDto[""x""])', '2026-12-07 23:18:42.564575')
ON CONFLICT (id) DO NOTHING;

-- ------------------------------------------------------------
-- 16. PL/pgSQL-функции (специальные операции БД)
-- ------------------------------------------------------------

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
-- Конец скрипта миграции
-- ============================================================================
