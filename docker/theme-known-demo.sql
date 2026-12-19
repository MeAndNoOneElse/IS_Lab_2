-- Addressed migration of our own checks and initial neutral demo set.
-- Exact ID + old name required; no user rows, history or passwords are changed.
\set ON_ERROR_STOP on
BEGIN;
SET LOCAL search_path TO s465029;
SET LOCAL lock_timeout = '5s';
LOCK TABLE book_creature, magic_city, ring IN SHARE ROW EXCLUSIVE MODE;
DO $$
DECLARE entry record;
DECLARE city_key bigint;
DECLARE ring_key bigint;
BEGIN
    FOR entry IN SELECT * FROM (VALUES
        (1, 'Тихий', 'Бри'), (6, 'Лесной', 'Ривенделл'), (7, 'Мирный', 'Шир'),
        (8, 'Речной', 'Хогвартс'), (9, 'Дальний', 'Хогсмид')
    ) AS cities(id, old_name, new_name) LOOP
        IF EXISTS (SELECT 1 FROM magic_city WHERE id = entry.id AND name = entry.old_name) THEN
            IF EXISTS (SELECT 1 FROM magic_city WHERE name = entry.new_name) THEN
                RAISE EXCEPTION 'Target city already exists: %', entry.new_name;
            END IF;
            UPDATE magic_city SET name = entry.new_name,
                governor = CASE entry.new_name WHEN 'Шир' THEN 'HOBBIT'
                    WHEN 'Ривенделл' THEN 'ELF' ELSE 'HUMAN' END
            WHERE id = entry.id AND name = entry.old_name;
        END IF;
    END LOOP;
    FOR entry IN SELECT * FROM (VALUES
        (1, 'Луна', 'Барахир'), (6, 'Свет', 'Единое'), (7, 'Луч', 'Нарья'),
        (8, 'Заря', 'Нэнья'), (9, 'День', 'Вилья')
    ) AS rings(id, old_name, new_name) LOOP
        IF EXISTS (SELECT 1 FROM ring WHERE id = entry.id AND name = entry.old_name) THEN
            IF EXISTS (SELECT 1 FROM ring WHERE name = entry.new_name) THEN
                RAISE EXCEPTION 'Target ring already exists: %', entry.new_name;
            END IF;
            UPDATE ring SET name = entry.new_name WHERE id = entry.id AND name = entry.old_name;
        END IF;
    END LOOP;
    FOR entry IN SELECT * FROM (VALUES
        (2, 'Бор', 'Бильбо', 'Шир', NULL, 'HOBBIT'),
        (5, 'Лис', 'Боромир', 'Ривенделл', NULL, 'HUMAN'),
        (7, 'Ива', 'Арагорн', 'Бри', 'Барахир', 'HUMAN'),
        (8, 'Ник', 'Фарамир', 'Бри', NULL, 'HUMAN'),
        (12, 'Эля', 'Галадриэль', 'Ривенделл', 'Нэнья', 'ELF'),
        (18, 'Олег', 'Джинни', 'Хогвартс', NULL, 'HUMAN'),
        (20, 'Инга', 'Невилл', 'Хогвартс', NULL, 'HUMAN'),
        (41, 'Лев', 'Фродо', 'Шир', 'Единое', 'HOBBIT'),
        (42, 'Мира', 'Сэм', 'Шир', NULL, 'HOBBIT'),
        (43, 'Тим', 'Гарри', 'Хогвартс', NULL, 'HUMAN'),
        (44, 'Яна', 'Гермиона', 'Хогвартс', NULL, 'HUMAN'),
        (45, 'Рой', 'Рон', 'Хогвартс', NULL, 'HUMAN'),
        (46, 'Ася', 'Драко', 'Хогвартс', NULL, 'HUMAN'),
        (48, 'Дан', 'Элронд', 'Ривенделл', 'Вилья', 'ELF')
    ) AS creatures(id, old_name, new_name, city, ring_name, kind) LOOP
        IF EXISTS (SELECT 1 FROM book_creature WHERE id = entry.id AND name = entry.old_name) THEN
            IF EXISTS (SELECT 1 FROM book_creature WHERE name = entry.new_name) THEN
                RAISE EXCEPTION 'Target creature already exists: %', entry.new_name;
            END IF;
            SELECT id INTO STRICT city_key FROM magic_city WHERE name = entry.city;
            ring_key := NULL;
            IF entry.ring_name IS NOT NULL THEN
                SELECT id INTO STRICT ring_key FROM ring WHERE name = entry.ring_name;
            END IF;
            UPDATE book_creature SET name = entry.new_name, creature_type = entry.kind,
                creature_location_id = city_key, ring_id = ring_key, version = version + 1
            WHERE id = entry.id AND name = entry.old_name;
        END IF;
    END LOOP;
END $$;
COMMIT;
