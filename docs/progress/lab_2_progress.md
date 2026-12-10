# Прогресс выполнения лабораторной работы №2 (Information Systems)

Источник задач: `docs/plans/luminous-prancing-frost.md` (полный план реализации).
Стек: Spring MVC + EclipseLink (JPA) + PostgreSQL + Java 17 + Gradle + Thymeleaf + WebSocket (STOMP/SockJS).
БД: `jdbc:postgresql://pg:5432/studs`, пользователь `s465029`, схема `s465029`.

## Стадии выполнения

| № | Стадия | Статус | Комментарий |
|---|--------|--------|-------------|
| 1 | Gradle-проект: `build.gradle`, `application.properties`, `persistence.xml` (EclipseLink), конфиги `JpaConfig`, `WebMvcConfig`, `WebSocketConfig`, `Lab2Application` | ✅ Готово | Компиляция `./gradlew compileJava` проходит с JDK 17 |
| 2 | Подключение к БД и применение `db/init_schema.sql` + `db/functions.sql` | ✅ Готово | SSH-туннель через helios.cs.ifmo.ru:2222 (user s465029, pwd Wetv#0360) → localhost:5433 → pg:5432/studs. init_schema.sql и functions.sql применены, все 5 функций протестированы с тестовыми данными и возвращают корректные результаты. |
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

## Заблокировано / требует внимания

- **Сеть**: хост `pg:5432` недоступен из текущей среды (`Name or service not known`). Схема и функции не применены к БД. Проверка CRUD через UI и спецопераций через реальную БД возможна только после появления доступа.
- **Remote**: в репозитории не настроен `origin` — `git push` невозможен без адреса удалённого репозитория.

## Версии инструментов

- Gradle 8.14 (wrapper), OpenJDK 17 (`/c/Users/Eternal_Core/jdk17/jdk-17.0.12+7`), системный Java 1.8 не подходит.
- psql 17.10 доступен локально.
