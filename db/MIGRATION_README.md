# Миграция БД на другой сервер

## Файл
`db/migration_to_another_server.sql` — полный дамп схемы, функций и данных текущей базы `studs` (схема `s465029`).

## Что включает
1. Создание схемы `s465029`
2. Все 4 последовательности (`book_creature_seq`, `coordinates_seq`, `magic_city_seq`, `ring_seq`) с актуальными `last_value`
3. Все 6 таблиц: `coordinates`, `ring`, `magic_city`, `users`, `book_creature`, `import_history`
   - Включая первичные ключи, `UNIQUE`, `CHECK`, `FOREIGN KEY`, `NOT NULL`
   - Индексы для фильтрации/сортировки/JOIN
4. Все данные из всех таблиц (включая пользователей `admin`, `testuser123`, `testuser456`, `user`, `1` и историю импорта)
5. Все 5 PL/pgSQL-функций:
   - `sum_attack_level()`
   - `find_by_name_substring(p_substring)`
   - `unique_attack_levels()`
   - `swap_rings(p_id1, p_id2)`
   - `destroy_elf_cities()`

## Как применить на целевом сервере

### Способ A: через psql (рекомендуется)
```bash
# 1. Убедиться, что целевая БД существует и доступна
# 2. Применить скрипт
psql -h <целевой_хост> -U <пользователь> -d <база_данных> -f db/migration_to_another_server.sql

# Пример:
psql -h pg -U s465029 -d studs -f db/migration_to_another_server.sql
```

### Способ B: через pg_dump / pg_restore (альтернатива)
Если на целевом сервере нужна точно такая же структура и можно использовать дамп:
```bash
# На исходном сервере:
pg_dump -h localhost -U s465029 -d studs -n s465029 > lab2_schema_dump.sql

# На целевом сервере:
psql -h <цель> -U <пользователь> -d <база> -f lab2_schema_dump.sql
```

## Важные замечания
- Скрипт использует `ON CONFLICT DO NOTHING` для вставок — безопасно запускать повторно.
- Если целевой сервер использует другое имя схемы, замените `s465029` на нужное имя (и в `search_path`, и в определениях функций).
- Пароли пользователей хранятся в виде bcrypt-хешей, поэтому логин `admin` / пароль `admin` продолжит работать без изменений.
- После запуска миграции запустите приложение — оно подключится к целевой БД по настройкам в `src/main/resources/application.properties` (или через переменные окружения `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`).

## Проверка после миграции
```bash
# Проверить таблицы
psql -h <цель> -U <пользователь> -d <база> -c "\dt s465029.*"

# Проверить функции
psql -h <цель> -U <пользователь> -d <база> -c "\df s465029.*"

# Проверить данные
psql -h <цель> -U <пользователь> -d <база> -c "SELECT count(*) FROM s465029.book_creature;"
psql -h <цель> -U <пользователь> -d <база> -c "SELECT * FROM s465029.users;"
```
