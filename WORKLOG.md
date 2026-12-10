# WORKLOG — Завершение доработки Лабы 2

## Дата
09.12.2026

## Правки конкурентного доступа по замечаниям (добавлено 10.12.2026)

### Замечания
1. «Зачем ReentrantLock в BookCreatureService? Такая блокировка работает только внутри одного
   экземпляра приложения и скрывает проблему конкурентного доступа. Нужно убрать локальную
   блокировку и выполнять проверку и сохранение в одной транзакции уровня SERIALIZABLE,
   а конфликт сериализации корректно обрабатывать как 409 Conflict.»
2. «OptimisticLockException фактически не возникнет, потому что отсутствует @Version. Нужно
   версионирование, чтобы система обнаруживала попытку сохранения устаревших данных.»
3. Проблемные места: обновление (lost update) — блокировка при чтении; удаление — race
   между проверкой и удалением; создание с уникальным именем — защита от гонки.

### Что сделано (src/main/java/com/itmo/lab2/service/BookCreatureService.java)
- Убран остаток локальной блокировки: `synchronized (dto.getName().intern())` в `create()`.
- `create()`: проверка `existsByName()` и INSERT в одной транзакции `SERIALIZABLE`; конфликт
  уникальности → `ConflictException` (409), конфликт сериализации → 409 через
  `ConcurrencyFailures.isConflict()`.
- `update()`: блокирующее чтение строки `SELECT ... FOR UPDATE`
  (`BookCreatureRepository.findByIdForUpdate()`), предотвращающее lost update; явная проверка
  версии из формы (`@Version`) стала опциональной: если версия не передана (API/JMeter),
  защита обеспечивается уровнями `@Version` + `SERIALIZABLE`.
- `delete()`: проверка связанности и удаление в одной SERIALIZABLE-транзакции после
  блокирующего чтения — race condition «проверка–удаление» устранён.
- `BookCreatureRepository`: новый `findByIdForUpdate()`; в `save()` блокировка версии
  (`em.lock(OPTIMISTIC)`) теперь только для существующих строк; удалены ставшие ненужными
  `deleteById()`/`findByIdWithRelations()`.
- `MagicCityService`: `create()`/`update()`/`delete()` — изоляция `SERIALIZABLE`
  (программная уникальность названия города защищается так же), уведомление WebSocket
  только после коммита (`afterCommit`).
- Обработчики: `AjaxExceptionHandler.handleGeneric` теперь возвращает `ResponseEntity` со
  статусом 409 для конфликтов (раньше `@ResponseStatus(500)` на методе перебивал
  `response.setStatus(409)` — конфликт сериализации уходил клиенту как 500).
- Unit-тесты `BookCreatureServiceTest`: добавлены тесты конфликта имени, конфликта версий,
  отсутствия версии, 404 при удалении/обновлении несуществующего. Все тесты зелёные.

### Проверка вживую (PostgreSQL 17 в Docker + запущенное приложение, 10.12.2026)
4 почти одновременных HTTP-запроса (curl --parallel --parallel-immediate, группы --next):

| Сценарий | Результат |
|---|---|
| 4 × CREATE с одинаковым именем `ConcUniqueName` | **302 / 409 / 409 / 409**, в БД ровно одна запись |
| 4 × UPDATE одной записи (без version) | **302 / 409 / 409 / 409**, версия в БД 1→2, потерянных обновлений нет |
| 4 × UPDATE одной записи (с одинаковой версией) | **302 / 409 / 409 / 409** |
| 1 × UPDATE с устаревшей версией | **409**, «Существо … уже изменено другим пользователем…» |
| 4 × DELETE одной записи | **302 / 409 / 409 / 409**, запись удалена ровно один раз |
| Sequential CRUD, страницы списка/форм/детали | 200/302 — не сломаны |

### Полный прогон Apache JMeter 5.6.3 по плану (10.12.2026)

План `jmeter_test_plan.jmx` запущен headless: `jmeter -n -t jmeter_test_plan.jmx -l results.jtl -e -o report`..
По ходу прогона в **самом JMX-плане** найдены и исправлены дефекты (план раньше ни разу не запускался
целиком — отчёт от 10.12.2026 об «исправлении таймеров» это подтверждал):

| № | Дефект плана | Исправление |
|---|---|---|
| 1 | Адрес сэмплеров задан свойством `HTTPSampler.encoded_path` — JMeter его **не читает**, все запросы шли на `/` и получали 302-редирект, обманчиво проходя ассерты «302» | Все 8 сэмплеров → `HTTPSampler.path` |
| 2 | Тело логина лежало в `<stringProp name="HTTPSampler.postBodyRaw">{json}</stringProp>` вне структуры Arguments — JMeter его игнорирует (500 «Required request body is missing») | Стандартный raw-body блок: `boolProp postBodyRaw=true` + `HTTPArgument` с `Argument.metadata "="` |
| 3 | `HeaderManager` использовал несуществующий `guiclass="HeaderManager"` — JMeter **молча отбрасывал** весь менеджер заголовков (Content-Type: application/json не уходил, заголовков Authorization не было) | `guiclass="HeaderPanel"` |
| 4 | Устаревший хардкод JWT как `default_value` RegexExtractor маскировал провал авторизации (CRUD «успешно» получал 302-редирект на /login) | `default_value` пустой — провал авторизации виден как 401 |
| 5 | `${__threadNum + 1}` не вычисляется JMeter'ом (нет арифметики в ${}) | `${__threadNum}` |
| 6 | Переменные Thread Group (`${creatureName}`, `${conflictName}`) в этом плане не инициализировались | Значения inline: `JMeterTestCreature_${__threadNum}`, `ConcurrentUniqueName` |

Итог финального прогона (4 потока, барьеры SynchronizingTimer на 05–07, чистая БД с сид-записями id=2/4/10/17):

| Транзакция | Результат сэмплов | Проверка по БД |
|---|---|---|
| 01 Логин JWT | **200 × 4** | токен получен всеми потоками |
| 02 Создание (уникальные имена) | 302×1 + 409×3 | создана ровно одна запись `JMeterTestCreature_4` (SSI rw-конфликты конкурентных INSERT — штатно для SERIALIZABLE, retry проходит) |
| 03 Редактирование id=2 | 302×1 + 409×3 | имя `SeedEdit2`→`EditedByUser_3`, version 0→1 — записал ровно один поток |
| 04 Удаление id=4 | 302×1 + 409×1 + 404×2 | запись удалена ровно один раз |
| 05 Параллельное обновление id=17 | **302×1 + 409×3** | `UpdateTarget17`→`ConcurrentUpdate_2`, version 0→1 — lost update отсутствует |
| 06 Параллельное удаление id=10 | **302×1 + 409×3** | запись удалена ровно один раз |
| 07 Уникальность имени | **302×1 + 409×3** | в БД ровно одна запись `ConcurrentUniqueName` |
| 08 Импорт (страница) | 200 × 4 | страница доступна |

> **Примечание к строке 08:** в этом прогоне блок 08 ещё был «старым» (только GET страницы
> импорта). Вечером 10.12.2026 блок 08 переделан на честную загрузку файла — см. раздел ниже.

Примечание: built-in summariser показывает «0» — из-за TransactionController (`parent=true`);
авторитетные данные — в CSV (`results.jtl`) и HTML-дашборде.

Дополнительно усилен `JwtAuthFilter`: пустой/битый Bearer-токен больше не даёт 500-ю
(`MalformedJwtException`), запрос проходит как неаутентифицированный.

### Тест 08 «Импорт» переделан честно + защита импорта (10.12.2026, вечер)

Старый блок 08 лишь открывал страницу `/import` (ничего реально не импортировал), а его
ассерт «200 или 302» падал сам по себе: ResponseAssertion без OR-флага требует совпадения
со всеми строками сразу (200 ≠ 302 → ассерт невыполним по построению). Переделано:

1. **Новый тестовый файл импорта** `test_import/import_jmeter.json` (2 существа, координаты > 0) —
   отдельный от файлов ручных проверок, описан в `test_import/IMPORT_TEST_FILES.md`.
2. **JSR223 PreProcessor** в блоке 08 генерирует для каждого потока свой уникальный файл
   (`import_jmeter_t<N>_<timestamp>.json`) с уникальными именами существ — план можно
   перезапускать без сброса данных, история честно привязывается к конкретному прогону.
3. **Реальная multipart-загрузка**: структура JMX — `elementProp name="HTTPsampler.Files"
   elementType="HTTPFileArgs"` с `HTTPFileArg` (`File.path`/`File.paramname`/`File.mimetype`)
   и `HTTPSampler.DO_MULTIPART_POST=true`. (Файловый аргумент внутри `Arguments` JMeter не
   распознаёт — проверено на живом приложении.)
4. **Честные ассерты**: 302 после загрузки + в `/import/history` запись по файлу именно этого
   потока (`${importMarker}`) со статусом «успешно» — проигравший поток своё имя в истории
   не найдёт и упадёт по-настоящему.
5. **Устранена гонка импорта**: `ImportService.importFromFile` теперь работает в транзакции
   `SERIALIZABLE` (Spring `@Transactional(isolation = Isolation.SERIALIZABLE)`; раньше был
   `jakarta.transaction.Transactional` без указания изоляции). При одновременном импорте
   одна транзакция коммитится, конкуренты получают 409 Conflict — дубликаты в БД исключены
   (без этого 4 параллельных импорта создали 12 дублей существ).
6. Итог чистого прогона: 01 — 200×4; 02–07 — «первому ок, остальным 409/404»; 08 —
   upload 302×1 + 409×3, история честно отражает результат каждого потока; дубликатов в БД 0.

### Обновлены документы
- `README.md` (разделы 4.3, 5 — уровень изоляции и ожидаемые результаты),
- `jmeter_exp/JMETER_TEST_REPORT.md` (разделы 2, 3.3, 4, 5, 6),
- `jmeter_exp/jmeter_test_plan.jmx` (описания/комментарии ожидаемых результатов для блоков 03–07).

## Дата (исходный лог)
09.12.2026

## Что было сделано

### 1. Доступ к инфраструктуре
- Java 17 (Microsoft build), Gradle 8.14 — доступны
- PostgreSQL 18 на localhost:5432, база `studs`, схема `s465029`
- Пользователь `s465029` / пароль из `application.properties` — доступ к БД подтверждён
- `sudo` настроен для пользователя `eter-core` (работает без пароля)

### 2. Новая база данных `is_labs`
- Создана: `CREATE DATABASE is_labs` (от имени `postgres`)
- Схема `s465029` создана, права выданы пользователю `s465029`
- Применён `src/main/resources/db/init_schema.sql` (таблицы + индексы + колонка `version`)
- Применён `src/main/resources/db/functions.sql` (5 PL/pgSQL-функций)
- Применён `db/migration_add_lab2_entities.sql` (таблицы `users`, `import_history`)
- Пользователь `admin` / `admin` создаётся через `DataInitializer` при запуске

### 3. Исправление `init_schema.sql` (баг с порядком индексов)
- Индексы на `book_creature` шли ДО создания таблицы — ошибка при создании на чистой БД
- Перенесены блок `CREATE INDEX` после `CREATE TABLE book_creature`

### 4. Исправление схемы существующей БД `studs`
- Добавлена колонка `version BIGINT NOT NULL DEFAULT 0` в `s465029.book_creature`
- Страница `/bookcreatures` перестала падать с 500 (стало 200)

### 5. Кодовые правки (по плану пользователя)
- `BookCreatureService.java`: убраны `createLocks`, `updateLocks`, `ReentrantLock`, `ConcurrentHashMap`, `getCreateLock`, `getUpdateLock`, `Thread.sleep`; методы `create()`/`update()`/`delete()` работают без блокировок, в изоляции `SERIALIZABLE`, с `broadcastAfterCommit()`
- `BookCreatureRepository.java`: добавлен временный метод `currentIsolation()` для проверки уровня изоляции → подтверждено `serializable`, затем метод удалён
- `BookCreatureService.java`: временное логирование уровня изоляции добавлено, проверено, затем удалено

### 6. Проверка уровня изоляции
- `current_setting('transaction_isolation')` в методе `create()` возвращает `serializable`
- `@Transactional(isolation = Isolation.SERIALIZABLE)` работает с `EclipseLinkJpaDialect`

### 7. Финальная проверка (на новой БД `is_labs`)
Приложение запущено на `http://localhost:45629`, подключено к `jdbc:postgresql://localhost:5432/is_labs`:

| Страница | Статус |
|---|---|
| `/login` | 200 |
| `/register` | 200 |
| `/import` | 200 |
| `/import/history` | 200 |
| `/magiccities` | 200 |
| `/rings` | 200 |
| `/special` | 200 |
| `/bookcreatures` | 200 |
| `POST /bookcreatures/new` | 302 (успешное создание) |

### 8. Уже реализовано до правок (проверено аудитом)
- `BookCreature.java`: `@Version`, `@Column(name="version")`, getter/setter
- `BookCreatureDto.java` / `BookCreatureListDto.java`: поле `version` + getter/setter
- `BookCreatureMapper.java`: `@Mapping(target="version", ignore=true)`
- `BookCreatureController.editForm()`: `form.setVersion(dto.getVersion())`
- `form.html`: `<input type="hidden" th:field="*{version}"/>`
- `JpaConfig.java`: `EclipseLinkJpaDialect`, `eclipselink.cache.shared.default=false`
- `ConflictException.java`, `ConcurrencyFailures.java`
- `GlobalExceptionHandler.java`: `ConflictException` → 409, `ConcurrencyFailures.isConflict()` в `handleGeneric`
- `AjaxExceptionHandler.java`: `ConflictException` → 409, `ConcurrencyFailures.isConflict()` в `handleGeneric`

## Ограничения

## Статус

### Исправление импорта (добавлено 09.12.2026)
- `ImportService.validateDtos()`: добавлена проверка существования `creatureLocationId` (город) и `ringId` (кольцо) — несуществующие ссылки теперь вызывают ошибку валидации и полный откат транзакции
- `ImportService.createCreatureFromDto()`: добавлен `throw new EntityNotFoundException()` если город/кольцо не найдены (защита на уровне создания)
- `import_invalid_references.json` теперь корректно отвергается: "город с id=99999 не найден; кольцо с id=88888 не найдено"
- Созданы новые корректные файлы: `import_correct_2.json` (3 существа), `import_correct_3.json` (2 существа), `import_correct_with_nulls.json` (nullable поля)
- `IMPORT_TEST_FILES.md` обновлен со списком новых файлов
