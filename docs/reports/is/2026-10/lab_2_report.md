# Отчёт по лабораторной работе №1 «Information Systems»

**Диапаислина/группа:** 5_IS  
**Вариант:** 17 (классы BookCreature, Coordinates, MagicCity, Ring, перечисление BookCreatureType)  
**Стек:** Java 17, Spring MVC (Spring Boot 3.1.5), EclipseLink 4.0.2 (JPA), PostgreSQL, Gradle, Thymeleaf, WebSocket (STOMP/SockJS)  
**БД:** `jdbc:postgresql://pg:5432/studs`, пользователь `s465029`, схема `s465029`  
**Модуль:** `lab_2/`  
**Статус:** функционал реализован, компиляция и тесты проходят; применение схемы к БД отложено из-за недоступности хоста `pg` из текущей среды.

---

## 1. Текст задания

(Копия `lab_2/TASK.md`)

```
Реализовать информационную систему, которая позволяет взаимодействовать с объектами класса BookCreature, описание которого приведено ниже:

public class BookCreature {
private long id; //Значение поля должно быть больше 0, Значение этого поля должно быть уникальным, Значение этого поля должно генерироваться автоматически
private String name; //Поле не может быть null, Строка не может быть пустой
private Coordinates coordinates; //Поле не может быть null
private java.time.LocalDate creationDate; //Поле не может быть null, Значение этого поля должно генерироваться автоматически
private int age; //Значение поля должно быть больше 0
private BookCreatureType creatureType; //Поле может быть null
private MagicCity creatureLocation; //Поле может быть null
private int attackLevel; //Значение поля должно быть больше 0
private Float defenseLevel; //Значение поля должно быть больше 0, Поле может быть null
private Ring ring; //Поле может быть null
}
public class Coordinates {
private long x;
private long y;
}
public class MagicCity {
private String name; //Поле не может быть null, Строка не может быть пустой
private float area; //Значение поля должно быть больше 0
private long population; //Значение поля должно быть больше 0
private java.util.Date establishmentDate;
private BookCreatureType governor; //Поле не может быть null
private Boolean capital; //Поле не может быть null
private Double populationDensity; //Значение поля должно быть больше 0
}
public class Ring {
private String name; //Поле не может быть null, Строка не может быть пустой
private Long power; //Значение поля должно быть больше 0, Поле может быть null
}
public enum BookCreatureType {
HOBBIT,
ELF,
HUMAN,
GOLLUM;
}
Разработанная система должна удовлетворять следующим требованиям:

Основное назначение информационной системы - управление объектами, созданными на основе заданного в варианте класса.
Необходимо, чтобы с помощью системы можно было выполнить следующие операции с объектами: создание нового объекта, получение информации об объекте по ИД, обновление объекта (модификация его атрибутов), удаление объекта. Операции должны осуществляться в отдельных окнах (интерфейсах) приложения. При получении информации об объекте класса должна также выводиться информация о связанных с ним объектах.
При создании объекта класса необходимо дать пользователю возможность связать новый объект с объектами вспомогательных классов, которые могут быть связаны с созданным объектом и уже есть в системе.
Выполнение операций по управлению объектами должно осуществляться на серверной части (не на клиенте), изменения должны синхронизироваться с базой данных.
На главном экране системы должен выводиться список текущих объетов в виде таблицы (каждый атрибут объекта - отдельная колонка в таблице). При отображении таблицы должна использоваться пагинация (если все объекты не помещаются на одном экране).
Нужно обеспечить возможность фильтровать/сортировать строки таблицы, которые показывают объекты (по значениям любой из строковых колонок). Фильтрация элементов должна производиться только по полному совпадению.
Переход к обновлению (модификации) объекта должен быть возможен из таблицы с общим списком объектов и из области с визуализацией объекта (при ее реализации).
При добавлении/удалении/изменении объекта, он должен автоматически появиться/исчезнуть/измениться в интерфейсах у других пользователей, авторизованных в системе.
Если при удалении объекта с ним связан другой объект, операция должна быть отменена, пользователю нужно сообщить о невозможности удаления объекта.
Пользователи должны иметь возможность просмотра всех объектов. Для модификации объекта должно открываться отдельное диалоговое окно. При вводе некорректных значений в поля объекта должны появляться информативные сообщения о соответствующих ошибках.
В системе должен быть реализован отдельный пользовательский интерфейс для выполнения специальных операций над объектами:

Рассчитать сумму значений поля attackLevel для всех объектов.
Вернуть массив объектов, значение поля name которых начинается с заданной подстроки.
Вернуть массив уникальных значений поля attackLevel по всем объектам.
Совершить обмен кольцами (указать id персонажей).
Уничтожить города эльфов.
Представленные операции должны быть реализованы в качестве функций БД, которые необходимо вызывать из уровня бизнес-логики приложения.

Особенности хранения объектов, которые должны быть реализованы в системе:

Организовать хранение данных об объектах в реляционной СУБД (PostgreSQL). Каждый объект, с которым работает ИС, должен быть сохранен в базе данных.
Все требования к полям класса (указанные в виде комментариев к описанию классов) должны быть выполнены на уровне ORM и БД.
Для генерации поля id использовать средства базы данных.
Для подключения к БД на кафедральном сервере использовать хост pg, имя базы данных - studs, имя пользователя/пароль совпадают с таковыми для подключения к серверу.
При создании системы нужно учитывать следующие особенности организации взаимодействия с пользователем:

Система должна реагировать на некорректный пользовательский ввод, ограничивая ввод недопустимых значений и информируя пользователей о причине ошибки.
Переходы между различными логически обособленными частями системы должны осуществляться с помощью меню.
При добавлении/удалении/изменении объекта, он должен автоматически появиться/исчезнуть/измениться на области у всех других клиентов.
При разработке ИС должны учитываться следующие требования:

В качестве основы для реализации ИС необходимо использовать Spring MVC.
Для создания уровня хранения необходимо использовать EclipseLink.
Разные уровни приложения должны быть отделены друг от друга, разные логические части ИС должны находиться в отдельных компонентах.
Содержание отчёта:

Текст задания.
UML-диаграммы классов и пакетов разработанного приложения.
Исходный код системы или ссылка на репозиторий с исходным кодом.
Выводы по работе.
Вопросы к защите лабораторной работы:

Шаблоны проектирования и архитектурные шаблоны.
Платформа Jakarta EE. Виды компонентов.
Jakarta EE. Управляемые бины. CDI-бины.
Концепция ORM. Библиотеки ORM Hibernate и EclipseLink. Особенности, API, сходства и отличия.
Технология Jakarta Persistence. Особенности, API, интеграция с ORM-провайдерами.
Технология Jakarta Data.
Платформа Spring. Сходства и отличия с Java EE.
Spring Boot.
Spring Data.
```

---

## 2. UML-диаграммы

Диаграммы оформлены в формате PlantUML:

- `docs/uml/class_diagram.puml` — диаграмма классов: сущности JPA (`BookCreature`, `Coordinates`, `MagicCity`, `Ring`, `BookCreatureType`), DTO, репозитории (`BaseRepository` и его наследники), сервисы, контроллеры, обработчик исключений, WebSocket-компонент, связи и зависимости между слоями.
- `docs/uml/package_diagram.puml` — диаграмма пакетов модуля `com.itmo.lab2` с распределением по архитектурным уровням (конфигурация, сущности, DTO, репозитории, сервисы, контроллеры, исключения, вебсокет, ресурсы, тесты) и зависимостями между уровнями.

Отобразить диаграммы можно любым PlantUML-рендерером (VS Code PlantUML extension, plantuml.com сервер и т.п.).

---

## 3. Исходный код

Код находится в модуле `lab_2/` этого репозитория. Структура:

```
lab_2/
  build.gradle                      — зависимости (Spring Boot web/thymeleaf/validation/websocket,
                                      EclipseLink 4.0.2, spring-orm/tx/jdbc, PostgreSQL JDBC), Java 17 toolchain
  settings.gradle                   — rootProject.name = 'lab_2'
  src/main/resources/
    application.properties          — подключение к pg:5432/studs (s465029), EclipseLink PostgreSQLPlatform
    META-INF/persistence.xml        — persistence-unit lab1PU, RESOURCE_LOCAL, EclipseLink provider
    db/init_schema.sql              — последовательности, таблицы, CHECK-констрейнты, внешние ключи
    db/functions.sql                — 5 pl/pgsql-функций специальных операций
    templates/                      — Thymeleaf-шаблоны (меню, список/форма/деталь BookCreature,
                                      города, кольца, спецоперации, ошибка)
  src/main/java/com/itmo/lab2/
    Lab2Application.java            — точка входа, исключена автоконфигурация Hibernate/DataSource
    config/
      JpaConfig.java                — DataSource, LocalContainerEntityManagerFactoryBean (EclipseLink),
                                      JpaTransactionManager, @EnableTransactionManagement
      WebMvcConfig.java             — ручная настройка Thymeleaf (ClassLoaderTemplateResolver,
                                      SpringTemplateEngine, ThymeleafViewResolver), статические ресурсы
      WebSocketConfig.java          — STOMP-эндпоинт /ws (с SockJS), брокер /topic, префикс /app
    entity/
      BookCreature.java, Coordinates.java, MagicCity.java, Ring.java, BookCreatureType.java
    dto/
      BookCreatureDto, BookCreatureListDto, CoordinatesDto, MagicCityDto,
      RingDto, BookCreatureTypeDto, SpecialOpResultDto
    repository/
      BaseRepository<T,ID>, BookCreatureRepository, MagicCityRepository,
      RingRepository, CoordinatesRepository   (EclipseLink EntityManager + Criteria API)
    service/
      BookCreatureService, MagicCityService, RingService, SpecialOperationsService
    websocket/
      ChangeBroadcaster             — рассылка уведомлений в /topic/creatures
    exception/
      EntityNotFoundException, ReferencedEntityException, GlobalExceptionHandler (@ControllerAdvice)
    controller/
      BookCreatureController, MagicCityController, RingController,
      SpecialOperationsController, MenuController
  src/test/java/com/itmo/lab2/
    BookCreatureServiceTest, MagicCityServiceTest, RingServiceTest, BookCreatureControllerTest
```

Все сущности и DTO написаны с явными конструкторами, геттерами и сеттерами (библиотека Lombok исключена из-за проблем с генерацией методов при сборке).

### Специальные операции (pl/pgsql-функции в `db/functions.sql`)

1. `sum_attack_level()` — сумма `attack_level` всех существ.
2. `find_by_name_substring(p_substring VARCHAR)` — существа, имя которых начинается с подстроки (`LIKE подстрока || '%'`).
3. `unique_attack_levels()` — уникальные значения `attack_level`.
4. `swap_rings(p_id1 BIGINT, p_id2 BIGINT)` — обмен значениями `ring_id` между двумя персонажами.
5. `destroy_elf_cities()` — удаление городов с `governor = 'ELF'` и количество удалённых.

Функции вызываются из `SpecialOperationsService` через `EntityManager.createNativeQuery(...)`.

### Покрытие требований из задания

| Требование | Реализация |
|---|---|
| CRUD BookCreature в отдельных интерфейсах | `@GetMapping`/`@PostMapping` на `/bookcreatures/new`, `/{id}`, `/{id}/edit`, `/{id}/delete` |
| Информация о связанных объектах при просмотре | `bookcreatures/detail.html` выводит Coordinates, MagicCity, Ring |
| Связывание при создании с существующими объектами | Форма criação содержит выпадающие списки городов и колец (`@ModelAttribute cities`, `rings`) |
| Серверная часть, синхронизация с БД | Сервисный слой с `@Transactional`, EclipseLink EntityManager, все изменения пишутся в PostgreSQL |
| Главный экран: таблица, все атрибуты — колонки, пагинация | `bookcreatures/list.html`, пагинация `page/size`, `hasPrev/hasNext`, tổng counting |
| Фильтрация по строковым колонкам (полное совпадение) | параметры `filterColumn`/`filterValue`, `CriteriaBuilder.equal` |
| Сортировка по колонкам | параметры `sort`/`dir`, `CriteriaBuilder.asc/desc` |
| Редактирование из таблицы и из детализации | ссылки «Изменить» в таблице и на странице просмотра |
| Автоматическое обновление у всех клиентов | WebSocket `/topic/creatures`, `ChangeBroadcaster.broadcastCreatureChanged()` после create/update/delete; клиент перезагружает страницу через SockJS/STOMP |
| Блокировка удаления связанного объекта + сообщение | `ReferencedEntityException`, страница `error.html` с сообщением |
| Валидация некорректного ввода + информативные сообщения | `@NotNull`, `@NotEmpty`, `@Min`, `@DecimalMin` в сущностях и DTO, `@Valid` в контроллерах, `GlobalExceptionHandler` |
| Меню для переходов между частями системы | `_menu.html` с навигацией (Главное меню, Существа, Города, Кольца, Спецоперации) |
| 5 спецопераций через функции БД | `SpecialOperationsController` + `SpecialOperationsService` + `special/operations.html` |
| Генерация id средствами БД | `GenerationType.IDENTITY` + последовательности и `DEFAULT nextval(...)` в DDL |
| Ограничения полей на уровне ORM и БД | JPA-аннотации (`@Column(nullable = false)`, `@Min`, `@DecimalMin`) + CHECK-констрейнты в `init_schema.sql` |

---

## 4. Выводы по работе

1. **Архитектура.** Приложение разделено на компоненты по ответственности: слой представления (Spring MVC контроллеры + Thymeleaf), сервисный слой (бизнес-логика и транзакции), уровень доступа к данным (EclipseLink JPA, Criteria API), слой конфигурации. Такой подход обеспечивает лёгкую поддержку и возможность замены отдельного уровня.
2. **EclipseLink как ORM-провайдер.** EclipseLink успешно заменяет Hibernate: настройка через `LocalContainerEntityManagerFactoryBean` с явным `PersistenceProvider`, генерация id средствами БД (IDENTITY/последовательности), работа с 관계를 `@OneToOne`/`@ManyToOne`, перечисления через `@Enumerated(EnumType.STRING)`.
3. **WebSocket-синхронизация.** STOMP через SockJS с публичным брокером `/topic` позволяет всем клиентам видеть изменения (создание/обновление/удаление существ) без перезагрузки вручную.
4. **Специальные операции на стороне БД.** Вынос 5 операций в pl/pgsql-функции снижает объём сетевого трафика и гарантирует атомарность (например, обмен кольцами одной транзакцией).
5. **Ограничения.** Изменения в интерфейсе отражаются через перезагрузку страницы по WebSocket-событию — достаточно для лабораторного масштаба; для production следовало бы частичное обновление фрагментов через AJAX/Fetch.
6. **Тестирование.** Написаны unit-тесты сервисного и контроллерного слоёв с Mockito (24 теста, проходят без подключения к реальной БД). Интеграционное тестирование с реальной PostgreSQL требует доступа к хосту `pg`.

---

## 5. Вопросы к защите лабораторной работы

**Шаблоны проектирования и архитектурные шаблоны.** В приложении использованы: Layered Architecture (контроллер → сервис → репозиторий → БД), Controller (Spring MVC `@Controller`), Template View (Thymeleaf), Data Access Object/Repository (`BaseRepository` и наследники), Service (`@Service` с бизнес-логикой), Front Controller (`DispatcherServlet` через Spring Boot), Exception Handler (`@ControllerAdvice`), Observer/издатель-подписчик (WebSocket-брокер `/topic`, клиенты signписываются на обновления), DTO (перенос данных между уровнями), Factory-подобное создание объектов в сервисах.

**Платформа Jakarta EE. Виды компонентов.** Jakarta EE — спецификации для корпоративной Java (сервлеты, JPA, валидация, вебсокеты и др.). Компоненты делятся на управляемые контейнером бины (CDI, EJB, сервлеты), ресурсы (источники данных, фабрики соединений) и прочие artefacts. В данной работе управление компонентами берет на себя Spring контейнер вместо Jakarta EE контейнера.

**Jakarta EE. Управляемые бины. CDI-бины.** Управляемый бин — объект,生命 цикл которого управляется контейнером (создание, внедрение зависимостей, Zerstörung). CDI (Contexts and Dependency Injection, JSR-330/346) предоставляет `@Inject`, `@Qualifier`, `@ApplicationScoped` и т.п. В работе вместо CDI используется Spring IoC (`@Autowired`, `@Service`, `@Controller`, `@Configuration`, `@Bean`).

**Концепция ORM. Hibernate и EclipseLink.** ORM — отображение объектов на реляционные таблицы. Hibernate — де-факто стандарт, богат 기능но, widely used. EclipseLink — реализация JPA от Eclipse Foundation, используется в работе по требованию варианта: поддерживает JPA-аннотации, Criteria API, кэширование, ленивую загрузку. API обоих схож (`EntityManager`, `@Entity`, `@Id`, `@OneToOne`), различаются в деталях настройки, именовании свойств и поддержке某些 Erweiterungen.

**Технология Jakarta Persistence.** Jakarta Persistence (JPA) — спецификация управления реляционными данными в Java: аннотации (`@Entity`, `@Table`, `@Id`, `@GeneratedValue`, `@OneToOne`, `@ManyToOne`, `@Enumerated`), API (`EntityManager`, `EntityManagerFactory`, `TypedQuery`, Criteria API), JPQL. В работе интеграция с провайдером EclipseLink через Spring `LocalContainerEntityManagerFactoryBean`.

**Технология Jakarta Data.** Jakarta Data — новая спецификация (Jakarta EE 10+) для упрощения доступа к данным через репозиторные интерфейсы (аналог Spring Data), автоматически реализуемых контейнером. В работе использован классический подход: репозитории на `EntityManager` с Criteria API без Jakarta Data.

**Платформа Spring. Сходства и отличия с Java EE.** Spring — комплексная платформа для корпоративной Java (IoC, AOP, MVC, транзакции, данные, безопасность). Сходства с Java EE: внедрение зависимостей, аннотационная конфигурация, поддержка транзакций, MVC. Отличия: Spring легче, работает в сервлето-контейнере без полноценного сервера приложений, более гибкая конфигурация, экосистема (Spring Boot, Spring Data, Spring Security).

**Spring Boot.** Spring Boot — автоконфигурация, «стартеры» зависимостей, встроенный сервер, ускорение разработки Spring-приложений. В работе используется `spring-boot-starter-web/thymeleaf/validation/websocket`, но автоконфигурация ORM (`HibernateJpaAutoConfiguration`, `DataSourceAutoConfiguration`) отключена в пользу явной настройки EclipseLink.

**Spring Data.** Spring Data — абстракция над хранилищами данных (`CrudRepository`, `JpaRepository`, автоматическая реализация интерфейсов репозиториев). В работе репозитории реализованы вручную на `EntityManager` + Criteria API, чтобы продемонстрировать работу с EclipseLink без Spring Data.

---

## Приложение

- `docs/progress/lab_2_progress.md` — прогресс выполнения стадий (обновляется после каждой коммита).
- `docs/plans/luminous-prancing-frost.md` — подробный план реализации.
