# План реализации лабораторной работы №2 (Information Systems)

## Контекст

В репозитории `Is_labs/lab_2` находится только `TASK.md` — задание на лабораторную. Необходимо разработать с нуля информационную систему управления объектами класса `BookCreature` (и связанных классов `Coordinates`, `MagicCity`, `Ring`, enum `BookCreatureType`) на стеке **Spring MVC + EclipseLink (JPA) + PostgreSQL + Java 17**, с фронтендом на **Thymeleaf** и **WebSocket** для синхронизации в реальном времени между клиентами.

Специальные операции (сумма attackLevel, поиск по подстроке имени, уникальные attackLevel, обмен кольцами, уничтожение городов эльфов) реализуются как **pl/pgsql-функции PostgreSQL**, вызываемые из бизнес-слоя.

База данных: `jdbc:postgresql://pg:5432/studs`, пользователь `s465029`, пароль `1vmY19of1acZQJli`, схема `s465029` (доступ подтверждён).

Поля и ограничения (из комментариев TASK.md):
- `BookCreature.id` — >0, уникально, автогенерация БД
- `BookCreature.name` — not null, не пустая
- `BookCreature.coordinates` — not null
- `BookCreature.creationDate` — not null, автогенерация
- `BookCreature.age` — >0
- `BookCreature.creatureType` — nullable
- `BookCreature.creatureLocation` — nullable
- `BookCreature.attackLevel` — >0
- `BookCreature.defenseLevel` — >0, nullable
- `BookCreature.ring` — nullable
- `Coordinates.x`, `Coordinates.y`
- `MagicCity.name` — not null, не пустая; `area` >0; `population` >0; `establishmentDate`; `governor` (enum, not null); `capital` (Boolean, not null); `populationDensity` >0
- `Ring.name` — not null, не пустая; `power` >0, nullable

## Технологический стек

| Компонент | Выбор |
|---|---|
| Язык | Java 17 |
| Сборка | Gradle |
| Веб-фреймворк | Spring MVC (spring-boot-starter-web) |
| ORM / Persistence | EclipseLink 4.0.2 (jakarta.persistence) |
| БД | PostgreSQL (org.postgresql:postgresql) |
| Шаблоны | Thymeleaf (spring-boot-starter-thymeleaf) |
| Валидация | Jakarta Bean Validation (spring-boot-starter-validation) |
| Real-time | Spring WebSocket (spring-boot-starter-websocket) |
| Логгирование | SLF4J |
| Тесты | JUnit 5 + Spring Boot Test |

## Структура модуля (пакет `com.itmo.lab2`)

```
src/main/java/com/itmo/lab2/
  config/             WebMvcConfig, WebSocketConfig, PersistenceConfig (EclipseLink JPA)
  entity/             BookCreature, Coordinates, MagicCity, Ring, BookCreatureType
  dto/                BookCreatureDto, MagicCityDto, RingDto, operation DTOs
  repository/         JPA-репозитории (EclipseLink EntityManager обёртки)
  service/            BookCreatureService, MagicCityService, RingService, DbFunctionService
  controller/         BookCreatureController, SpecialOperationsController, WebSocketController
  exception/          GlobalExceptionHandler, ValidationErrorResponse, ReferencedEntityException
  websocket/          change broadcaster (SimpMessagingTemplate)
src/main/resources/
  application.properties
  META-INF/persistence.xml        (EclipseLink, JDBC pg:5432/studs, s465029 schema)
  templates/                      Thymeleaf: list, view, create, edit, special operations
  db/                             init_schema.sql, functions.sql, data.sql
src/test/java/...                 сервисные и контроллерные тесты
```

## Проектирование сущностей (JPA/EclipseLink)

- `BookCreature` — `@Entity`, `@Table`, `@Id @GeneratedValue(strategy = GenerationType.IDENTITY)` (генерация БД), `@Version` опционально.
  - `coordinates` — `@OneToOne(cascade = ALL)`, `@JoinColumn`, not null
  - `creatureLocation` — `@ManyToOne`, `@JoinColumn`, nullable
  - `ring` — `@OneToOne`, `@JoinColumn`, nullable (Ring может appartenir одному BookCreature)
  - `creationDate` — `@Column(updatable = false)`, заполняется `LocalDate.now()` при создании (или через `@PrePersist`)
  - валидация: `@NotNull`, `@NotEmpty`, `@Min(1)`, `@Positive`
- `Coordinates` — `@Entity`, `x`, `y` (long)
- `MagicCity` — `@Entity`, `governor` `@Enumerated(EnumType.STRING)` not null, `capital` Boolean not null, `establishmentDate` `java.util.Date`
- `Ring` — `@Entity`, `power` Long nullable
- `BookCreatureType` — enum HOBBIT, ELF, HUMAN, GOLLUM

Все ограничения полей дублируются на уровне БД (CHECK-констрейнты, NOT NULL) через DDL-скрипт.

## Слой БД и pl/pgsql-функции

`db/init_schema.sql` — создание таблиц, последовательностей, внешних ключей, CHECK-ограничений (id > 0, age > 0, attackLevel > 0, defenseLevel > 0, area > 0, population > 0, populationDensity > 0, power > 0).

`db/functions.sql` — 5 pl/pgsql-функций:
1. `get_attack_level_sum()` → число (сумма attackLevel всех BookCreature)
2. `find_creatures_by_name_substring(text)` → набор BookCreature (name LIKE подстрока || '%')
3. `get_unique_attack_levels()` → массив уникальных attackLevel
4. `swap_rings(bigint, bigint)` — обмен кольцами между двумя персонажами по id
5. `destroy_elf_cities()` — удаление городов MagicCity, где governor = 'ELF' (с учетом ограничения удаления — если на город ссылаются BookCreature, операция блокируется)

Сервис `DbFunctionService` вызывает функции через `EntityManager.createNativeQuery(...)` / `StoredProcedureQuery`.

## Сервисный слой

- `BookCreatureService` — CRUD: create (с vinculàцией существующих Coordinates/MagicCity/Ring), findById (с загрузкой связанных объектов), update, delete (с проверкой: если на объект ссылаются другие — исключение с понятным сообщением), list с пагинацией/фильтром/сортировкой.
- Публикация WebSocket-события (`/topic/creatures`) после каждого изменения — широковещательное уведомление всем клиентам.
- `MagicCityService`, `RingService` — CRUD для вспомогательных объектов (нужны для связывания при создании BookCreature).
- `DbFunctionService` — вызов 5 функций БД.

## Контроллеры и UI (Thymeleaf)

- `GET /` — главная: пагинированная таблица BookCreature (каждый атрибут — колонка), фильтрация и сортировка по любой строковой колонке (точное совпадение).
- `GET /creatures/{id}` — просмотр объекта с информацией о связанных (Coordinates, MagicCity, Ring).
- `GET /creatures/new`, `POST /creatures` — создание, выбор существующих Coordinates/MagicCity/Ring из списков.
- `GET /creatures/{id}/edit`, `POST /creatures/{id}` — обновление (доступно и из таблицы, и из области просмотра).
- `POST /creatures/{id}/delete` — удаление с обработкой ошибки связанности.
- `GET /special/*`, `POST /special/*` — 5 отдельных интерфейсов для спецопераций с выводом результата.
- WebSocket: клиент подписывается на `/topic/creatures`, таблица обновляется без перезагрузки (через STOMP + SockJS или чистый WebSocket).

## Валидация и обработка ошибок

- `@Valid` в контроллерах, `MethodArgumentNotValidHandler` → информативные сообщения на русском.
- `ReferencedEntityException` → страница/модал с сообщением "Невозможно удалить: объект связан с ...".
- Все вводы ограничиваются недопустимыми значениями на уровне формы и БД.

## Отчёт

1. Текст задания (копия TASK.md).
2. UML-диаграмма классов и пакетов (PlantUML или draw.io).
3. Исходный код (ссылка на репозиторий).
4. Выводы по работе.
5. Подготовка к ответам на вопросы защиты (паттерны, Jakarta EE/CDI, ORM EclipseLink vs Hibernate, Jakarta Persistence/Data, Spring vs Java EE, Spring Boot, Spring Data).

## Порядок реализации (задачи)

1. Создать Gradle-проект, `build.gradle`, `application.properties`, `persistence.xml` (EclipseLink).
2. Подключиться к БД `pg:5432/studs`, применить `init_schema.sql`.
3. Реализовать сущности JPA + DTO.
4. Реализовать репозитории и сервисы CRUD BookCreature/Coordinates/MagicCity/Ring.
5. Реализовать 5 pl/pgsql-функций + `DbFunctionService`.
6. Контроллеры + Thymeleaf-шаблоны (список с пагинацией/фильтром/сортировкой, просмотр, создание, редактирование, удаление).
7. WebSocket-синхронизация между клиентами.
8. Глобальная обработка исключений и валидация с информативными сообщениями.
9. Интерфейсы 5 спецопераций.
10. Тесты сервисного и контроллерного слоёв.
11. UML-диаграммы + отчёт.
12. Коммиты в гит на каждом этапе + файл прогресса.

## Верификация

- `./gradlew build` — компиляция и тесты проходят.
- Подключение к `pg:5432/studs` под пользователем `s465029` — успешное.
- CRUD через UI: создание/чтение/обновление/удаление работают, 관련 объекты подгружаются.
- Пагинация, фильтрация (точное совпадение) и сортировка по строгой колонке работают.
- Удаление связанного объекта блокируется с понятной ошибкой.
- 5 спецопераций возвращают корректные результаты через функции БД.
- WebSocket: изменение у одного клиента отражается у другого без перезагрузки.
- Отчёт содержит все требуемые разделы.

## Прогресс

Хранится в отдельном файле: `docs/progress/lab_2_progress.md` (обновляется после каждого этапа и коммита).