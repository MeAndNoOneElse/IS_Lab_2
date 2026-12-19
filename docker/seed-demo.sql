-- Run only via the db service of this project's Compose stack (see README).
-- No deletes, explicit IDs or sequence resets. Existing demo names are not overwritten.
\set ON_ERROR_STOP on
BEGIN;
SET LOCAL search_path TO s465029;
SET LOCAL lock_timeout = '5s';
LOCK TABLE book_creature, coordinates, magic_city, ring IN SHARE ROW EXCLUSIVE MODE;
DO $$
DECLARE
    entry record;
    city_id bigint;
    ring_key bigint;
    coords_id bigint;
BEGIN
    FOR entry IN SELECT * FROM (VALUES
        ('Шир', 50, 500, 'HOBBIT', false),
        ('Ривенделл', 80, 800, 'ELF', false),
        ('Хогвартс', 30, 300, 'HUMAN', false),
        ('Хогсмид', 20, 100, 'HUMAN', false)
    ) AS cities(name, area, population, governor, capital) LOOP
        IF NOT EXISTS (SELECT 1 FROM magic_city WHERE name = entry.name) THEN
            INSERT INTO magic_city(name, area, population, governor, capital, population_density, establishment_date)
            VALUES (entry.name, entry.area, entry.population, entry.governor, entry.capital, 10, '2000-01-01');
        END IF;
        IF (SELECT count(*) FROM magic_city WHERE name = entry.name) <> 1 THEN
            RAISE EXCEPTION 'Ambiguous demo city: %', entry.name;
        END IF;
    END LOOP;
    FOR entry IN SELECT * FROM (VALUES ('Единое', 50), ('Нарья', 20), ('Нэнья', 30), ('Вилья', 40)) AS rings(name, power) LOOP
        IF NOT EXISTS (SELECT 1 FROM ring WHERE name = entry.name) THEN
            INSERT INTO ring(name, power) VALUES (entry.name, entry.power);
        END IF;
        IF (SELECT count(*) FROM ring WHERE name = entry.name) <> 1 THEN
            RAISE EXCEPTION 'Ambiguous demo ring: %', entry.name;
        END IF;
    END LOOP;
    FOR entry IN SELECT * FROM (VALUES
        ('Фродо', 'Шир', 'Единое', 'HOBBIT', 50, 12, 8, 1, 2),
        ('Сэм', 'Шир', NULL, 'HOBBIT', 38, 18, 10, 3, 4),
        ('Гарри', 'Хогвартс', NULL, 'HUMAN', 17, 20, 12, 5, 6),
        ('Гермиона', 'Хогвартс', NULL, 'HUMAN', 18, 22, 14, 7, 8),
        ('Рон', 'Хогвартс', NULL, 'HUMAN', 18, 15, 9, 9, 10),
        ('Драко', 'Хогвартс', NULL, 'HUMAN', 17, 16, 10, 11, 12),
        ('Гэндальф', 'Ривенделл', 'Нарья', 'HUMAN', 2000, 50, 40, 13, 14),
        ('Леголас', 'Ривенделл', NULL, 'ELF', 500, 35, 25, 15, 16)
    ) AS creatures(name, city, ring_name, kind, age, attack, defense, x, y) LOOP
        IF NOT EXISTS (SELECT 1 FROM book_creature WHERE name = entry.name) THEN
            SELECT id INTO STRICT city_id FROM magic_city WHERE name = entry.city;
            ring_key := NULL;
            IF entry.ring_name IS NOT NULL THEN
                SELECT id INTO STRICT ring_key FROM ring WHERE name = entry.ring_name;
            END IF;
            INSERT INTO coordinates(x, y) VALUES (entry.x, entry.y) RETURNING id INTO coords_id;
            INSERT INTO book_creature(name, coordinates_id, age, creature_type, creature_location_id,
                                      attack_level, defense_level, ring_id)
            VALUES (entry.name, coords_id, entry.age, entry.kind, city_id, entry.attack, entry.defense, ring_key);
        END IF;
    END LOOP;
END $$;
COMMIT;
