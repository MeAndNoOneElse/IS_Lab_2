-- ============================================================================
-- Сид-данные для JMeter-сценария (jmeter_exp/jmeter_test_plan.jmx)
--
-- ВАЖНО: выполнять на ЧИСТОЙ базе, после того как применены:
--   1) src/main/resources/db/init_schema.sql   (таблицы лабы 1, включая колонку version)
--   2) db/migration_add_lab2_entities.sql      (users, import_history)
--   3) src/main/resources/db/functions.sql     (PL/pgSQL-функции спецопераций)
--
-- Скрипт создаёт существа, которые ожидает план по фиксированным id:
--   id=2  -> POST /bookcreatures/2/edit   (транзакция 03)
--   id=4  -> POST /bookcreatures/4/delete (транзакция 04)
--   id=10 -> POST /bookcreatures/10/delete (транзакция 06)
--   id=17 -> POST /bookcreatures/17/edit   (транзакция 05)
-- и отодвигает последовательности, чтобы динамические объекты (создание/импорт)
-- получали id с 101 — без пересечений с сидами.
--
-- Если id 2/4/10/17 в вашей базе заняты другими данными (PK-конфликт) — БД не пустая:
-- либо отредактируйте пути в jmeter_test_plan.jmx, либо запустите на чистой базе.
-- ============================================================================

SET search_path TO s465029;

INSERT INTO coordinates (id, x, y) VALUES
    (2, 2, 2), (4, 4, 4), (10, 10, 10), (17, 17, 17);

INSERT INTO book_creature
    (id, name, coordinates_id, creation_date, age, creature_type, attack_level, defense_level, version)
VALUES
    (2,  'SeedEdit2',      2,  CURRENT_DATE, 30, 'HOBBIT', 10, 5.0, 0),
    (4,  'SeedDelete4',    4,  CURRENT_DATE, 25, 'ELF',    12, NULL, 0),
    (10, 'DeleteTarget10', 10, CURRENT_DATE, 28, 'ELF',    15, 1.5, 0),
    (17, 'UpdateTarget17', 17, CURRENT_DATE, 33, 'HUMAN',  20, 2.5, 0);

-- Динамические объекты (создание/импорт из JMeter) получат id с 101
SELECT setval('book_creature_seq', 100);
SELECT setval('coordinates_seq', 100);

-- Проверка (должно вернуть 4 существа и last_value=100):
-- SELECT id, name, version FROM book_creature ORDER BY id;
-- SELECT last_value FROM book_creature_seq;
