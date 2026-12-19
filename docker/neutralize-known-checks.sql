-- One-time, repeatable display-name migration of the checks recorded in WORKLOG.
-- Both ID and exact old name must match. Unknown/user-created rows are untouched.
\set ON_ERROR_STOP on
BEGIN;
SET LOCAL search_path TO s465029;
SET LOCAL lock_timeout = '5s';
DO $$
DECLARE entry record;
BEGIN
    FOR entry IN SELECT * FROM (VALUES
        (2, 'DockerSmokec8d94c88d1c34de2bb8503bd797771f1Minimal', 'Бор'),
        (5, 'DockerSmokeegnejaenlndpkhidpcfmdfbcnfgeekbdMinimal', 'Лис'),
        (7, 'DockerSmokeegnejaenlndpkhidpcfmdfbcnfgeekbdNew', 'Ива'),
        (8, 'DockerSmokeegnejaenlndpkhidpcfmdfbcnfgeekbdReuse', 'Ник'),
        (12, 'DockerSmokeegnejaenlndpkhidpcfmdfbcnfgeekbdNulls', 'Эля'),
        (18, 'DockerUi1797721754526', 'Олег'),
        (20, 'DockerUi1797721773252', 'Инга')
    ) AS names(id, old_name, new_name) LOOP
        IF EXISTS (SELECT 1 FROM book_creature WHERE id = entry.id AND name = entry.old_name) THEN
            IF EXISTS (SELECT 1 FROM book_creature WHERE name = entry.new_name) THEN
                RAISE EXCEPTION 'Target name already exists: %', entry.new_name;
            END IF;
            UPDATE book_creature SET name = entry.new_name, version = version + 1
            WHERE id = entry.id AND name = entry.old_name;
        END IF;
    END LOOP;
    IF EXISTS (SELECT 1 FROM magic_city WHERE id = 1 AND name = 'DockerSmokeegnejaenlndpkhidpcfmdfbcnfgeekbd City') THEN
        IF EXISTS (SELECT 1 FROM magic_city WHERE name = 'Тихий') THEN
            RAISE EXCEPTION 'Target city already exists';
        END IF;
        UPDATE magic_city SET name = 'Тихий' WHERE id = 1;
    END IF;
END $$;
UPDATE ring SET name = 'Луна'
WHERE id = 1 AND name = 'DockerSmokeegnejaenlndpkhidpcfmdfbcnfgeekbd Ring';
UPDATE users SET username = 'reader-demo'
WHERE id = 17 AND username = 'DockerUId3f075433d3843d0a5777f1ccc1ad036';
-- Preserve status, counts, owner, timestamps and history rows; shorten only test labels.
UPDATE import_history SET filename = 'проверка-' || id || '.json',
    error_message = replace(replace(replace(replace(error_message,
        'DockerSmokec8d94c88d1c34de2bb8503bd797771f1', 'Проба'),
        'DockerSmokeegnejaenlndpkhidpcfmdfbcnfgeekbd', 'Проба'),
        'DockerUi1797721754526', 'Проба'), 'DockerUi1797721773252', 'Проба')
WHERE (user_id = 1 AND id IN (3,4,6,9,11,13,14,15,16)
       AND filename IN (
           'DockerSmokec8d94c88d1c34de2bb8503bd797771f1minimal.json',
           'DockerSmokec8d94c88d1c34de2bb8503bd797771f1new-reuse.json',
           'DockerSmokeegnejaenlndpkhidpcfmdfbcnfgeekbdminimal.json',
           'DockerSmokeegnejaenlndpkhidpcfmdfbcnfgeekbdnew-reuse.json',
           'DockerSmokeegnejaenlndpkhidpcfmdfbcnfgeekbdrollback.json',
           'DockerSmokeegnejaenlndpkhidpcfmdfbcnfgeekbdnull-optionals.json',
           'DockerSmokeegnejaenlndpkhidpcfmdfbcnfgeekbdold-id.json',
           'DockerSmokeegnejaenlndpkhidpcfmdfbcnfgeekbdmissing-required.json',
           'DockerSmokeegnejaenlndpkhidpcfmdfbcnfgeekbdcreation-date.json'))
   OR (user_id = 17 AND id IN (19,21,22,23) AND filename IN (
           'DockerUi1797721754526-valid.json', 'DockerUi1797721773252-valid.json',
           'DockerUi1797721773252-invalid.json', 'DockerUi1797721773252-old.json'));
COMMIT;
