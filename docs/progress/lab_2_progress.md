# Прогресс выполнения лабораторной работы №2 (Information Systems)

Источник задач: `docs/plans/luminous-prancing-frost.md` (полный план реализации).
Стек: Spring MVC + EclipseLink (JPA) + PostgreSQL + Java 17 + Gradle + Thymeleaf + WebSocket (STOMP/SockJS).

Памятка для браузера: [Docker, доступ из другой сети и точная матрица JSON-импорта](../docker-import-guide.html).
БД: `jdbc:postgresql://pg:5432/studs`, пользователь `s465029`, схема `s465029`.

## Стадии выполнения

| № | Стадия | Статус | Комментарий |
|---|--------|--------|-------------|
| 1 | Gradle-проект: `build.gradle`, `application.properties`, `persistence.xml` (EclipseLink), конфиги `JpaConfig`, `WebMvcConfig`, `WebSocketConfig`, `Lab2Application` | ✅ Готово | Компиляция `./gradlew compileJava` проходит с JDK 17 |
| 2 | Подключение к БД и применение `db/init_schema.sql` + `db/functions.sql` | ✅ Готово | SSH-туннель через helios.cs.ifmo.ru:2222 (user s465029, pwd [удалено: используйте локальные секреты или менеджер паролей]) → localhost:5433 → pg:5432/studs. init_schema.sql и functions.sql применены, все 5 функций протестированы с тестовыми данными и возвращают корректные результаты. |
| 3 | Сущности JPA (`BookCreature`, `Coordinates`, `MagicCity`, `Ring`, `BookCreatureType`) + DTO (все с явными геттерами/сеттерами) | ✅ Готово | Lombok удалён, поля и валидация перенесены вручную |
| 4 | Репозитории (`BaseRepository`, `BookCreatureRepository` с пагинацией/фильтром/сортировкой, `MagicCityRepository`, `RingRepository`, `CoordinatesRepository`) + сервисы CRUD | ✅ Готово | Criteria API, EclipseLink EntityManager |
| 5 | 5 pl/pgsql-функций (`sum_attack_level`, `find_by_name_substring`, `unique_attack_levels`, `swap_rings`, `destroy_elf_cities`) + `SpecialOperationsService` | ✅ Готово (код) | Вызовы через `EntityManager.createNativeQuery`; не 적용ены на БД (см. стадию 2) |
| 6 | Контроллеры (`BookCreatureController`, `MagicCityController`, `RingController`, `SpecialOperationsController`, `MenuController`) + Thymeleaf-шаблоны (список с пагинацией/фильтром/сортировкой, просмотр, форма, удаление) | ✅ Готово |
| 7 | WebSocket-синхронизация (`ChangeBroadcaster`, `/topic/creatures`, SockJS/STOMP клиент в `_menu.html`) | ✅ Готово |
| 8 | Глобальная обработка исключений (`GlobalExceptionHandler`), валидация `@Valid`, страницы ошибок | ✅ Готово |
| 9 | Интерфейсы 5 спецопераций (`special/operations.html`, `SpecialOperationsController`) | ✅ Готово |
| 10 | Тесты сервисного и контроллерного слоёв (JUnit 5 + Mockito, без БД) | ✅ Готово | `./gradlew test` — 24 теста проходят |
| 11 | UML-диаграммы (классы + пакеты) и отчёт | 🕐 В progresse | Диаграммы и отчёт ещё предстоит оформить |
| 12 | Коммиты в гит на каждой стадии + push в remote | 🕐 Частично | 7 локальных коммитов сделаны по стадиям; `git remote -v` пуст — push не выполнен по выбору пользователя (remote нужно добавить вручную: `git remote add origin <URL> && git push -u origin master`) |

## Доработка JSON-импорта: вложенные город и кольцо

- Формат: `creatureLocation` / `ring` — вложенные объекты или null. Старые `creatureLocationId` / `ringId` и вложенные ID запрещены; неизвестные поля отклоняются локальным строгим Jackson-reader импорта, не меняя остальные API.
- `creationDate` также запрещено в файле (включая null): дата создания существа всегда генерируется сервером согласно TASK.md. `creatureLocation.establishmentDate` остаётся необязательной входной датой города.
- По точному имени существующий объект переиспользуется, переданные поля обновляются, отсутствующие сохраняются. Неоднозначное имя отклоняется. Повторное имя внутри одного файла использует один объект.
- Для нового города обязательны name, area, population, governor, capital, populationDensity; положительные числовые поля > 0. NOT NULL populationDensity подтверждён в текущей PostgreSQL. Новому кольцу достаточно name.
- Явный null очищает необязательные establishmentDate (YYYY-MM-DD) и power; null обязательного поля города — ошибка.
- Вся предметная запись выполняется существующим TransactionTemplate (SERIALIZABLE), включая обновления городов/колец. FAILED-история — после отката. ImportLockFilter и 409 параллельного импорта сохранены.
- Примеры и ручной сценарий: `test_import/IMPORT_TEST_FILES.md`; описание формата также в README и форме `/import`.
- Добавлены `ImportServiceTest` (обычный запуск `./gradlew test`) и opt-in `ImportDatabaseTest` (`IMPORT_DB_TESTS=true ./gradlew test --tests '*ImportDatabaseTest' --rerun-tasks`).
- Фактическая проверка после исправления creationDate по независимому review: `./gradlew test --rerun-tasks` — 80 успешных тестов, 2 opt-in пропущены; `IMPORT_DB_TESTS=true ./gradlew test --rerun-tasks` — все 82 успешны. Регрессии проверяют автоматическую дату, запрет входного creationDate (включая null) и совместимость шести корректных примеров test_import. Реальная PostgreSQL-проверка покрывает rollback обновлений и новых объектов, а также 409 при занятом advisory lock. Ранее через Playwright проверены успешная загрузка, ошибка с откатом и отклонение старого ringId.

## Docker и памятка по импорту (2026-12-20)

- Добавлены multi-stage `Dockerfile` (Gradle 8.14.0/JDK17 → JRE17, непривилегированный app) и `compose.yaml`:
  Thymeleaf/backend вместе, отдельный PostgreSQL17 с named volume и полным SQL bootstrap **новой** БД.
  Локальная БД не переносится и не изменяется контейнерами; порт db не публикуется.
- По умолчанию приложение доступно только на `http://localhost:45630/login`. Явные `APP_BIND_ADDRESS`/`APP_PORT`
  позволяют выбрать LAN bind; WAN требует отдельной настройки/проверки, не выполненной в рамках локального запуска.
- `docker/init-secrets.py` создаёт независимые секреты без вывода/перезаписи; Docker profile использует configtree.
  DataInitializer больше не сбрасывает существующий пароль/роль, Docker требует сильный bootstrap-пароль.
  Встроенный пароль БД удалён из исходной конфигурации; вне Docker нужен внешний DB_PASSWORD/настройка Spring.
- Из Spring Data starter исключён неиспользуемый Hibernate: исправлен реальный duplicate jaxb-core при упаковке bootJar.
- Выполнены обычные тесты (124 успешны, 2 opt-in пропущены), полный локальный PostgreSQL-набор (126 успешны),
  отдельные 2 opt-in и финальный полный набор из 126 тестов против Docker PostgreSQL,
  Docker build/up/healthcheck, HTTP+SQL smoke и Playwright UI импорт/история.
  Пересоздание обоих своих контейнеров сохранило все записи и пароль администратора.
- HTML-памятка содержит правила всех полей/значений, JSON-примеры, rollback, точные команды, сценарии LAN/HTTPS-туннеля/
  роутерного проброса и фактическую таблицу проверок. Прямой публичный доступ пока не выполнен:
  исходная security-конфигурация отключает CSRF/session fixation, нужен отдельный hardening или закрытый VPN/Access.
- В Playwright сохраняется ранее известная ошибка WebSocket `/ws`; HTTP-импорт/история работают.

## Исторические ограничения предыдущего этапа

- **Сеть**: хост `pg:5432` недоступен из текущей среды (`Name or service not known`). Схема и функции не применены к БД. Проверка CRUD через UI и спецопераций через реальную БД возможна только после появления доступа.
- **Remote**: в репозитории не настроен `origin` — `git push` невозможен без адреса удалённого репозитория.

## Версии инструментов

- Gradle 8.14 (wrapper), OpenJDK 17 (`/c/Users/Eternal_Core/jdk17/jdk-17.0.12+7`), системный Java 1.8 не подходит.
- psql 17.10 доступен локально.
