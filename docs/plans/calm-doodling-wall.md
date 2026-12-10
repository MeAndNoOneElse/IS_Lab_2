# План реализации исправлений 8 issue

## Контекст
Репозиторий: `MeAndNoOneElse/IS_Lab_1`, ветка `master`, последний коммит `cb00a84`.
Все 8 issue открыты автором `Vasliska1` (2026-10-27). Требуется исправить все 8, без пуша (пользователь проверит сам).

---

## Issue #1 — GET используется для delete/update/create (Нужны правильные HTTP-методы)

**Проблема:** `@GetMapping("/{id}/delete")` используется для удаления в трёх контроллерах. GET не должен быть небезопасным/неидемпotентным.

**Файлы:**
- `src/main/java/com/itmo/lab2/controller/MagicCityController.java:171` — `@GetMapping("/{id}/delete")`
- `src/main/java/com/itmo/lab2/controller/RingController.java:149` — `@GetMapping("/{id}/delete")`
- `src/main/java/com/itmo/lab2/controller/BookCreatureController.java:282` — `@GetMapping("/{id}/delete")`

**Решение:** Заменить `@GetMapping` на `@PostMapping` для delete-эндпоинтов. Шаблоны уже используют AJAX POST к `delete-ajax` (onclick возвращает false, href не следует), поэтому изменений в HTML не требуется.

---

## Issue #2 — try/catch не должен быть в контроллере

**Проблема:** В контроллерах есть try/catch вокруг вызовов сервиса. Ошибки должны обрабатываться на стороне сервиса и централизованно через `@ControllerAdvice`.

**Файлы:**
- `MagicCityController.java` — try/catch в create (114-121), update (147-154), delete (180-185), deleteAjax (201-208)
- `RingController.java` — try/catch в create (92-98), update (125-131), delete (158-162), deleteAjax (179-185)
- `BookCreatureController.java` — try/catch в create (186-192), update (258-264), delete (296-300), deleteAjax (320-328)
- `GlobalExceptionHandler.java` — уже существует как `@ControllerAdvice`

**Решение:** Удалить все блоки try/catch из методов контроллеров. Исключения будут прокидываться в `GlobalExceptionHandler`, который возвращает view "error" с `errorMessage`. Для AJAX-эндпоинтов (`deleteAjax`) ответ будет HTML-страницей ошибки (приемлемо для данной лабы).

---

## Issue #3 — Сервис перегружен, разделить на BookCreatureService, CoordinateService, mapper/validator. Использовать MapStruct

**Проблема:** `BookCreatureService` делает слишком много: CRUD существ, разрешение координат, ручное маппинг entity↔DTO.

**Решение:**
1. Создать `CoordinateService.java` — вынести логику `resolveCoordinates` (создание/обновление координат)
2. Создать MapStruct-мапперы:
   - `BookCreatureMapper` — BookCreature ↔ BookCreatureDto / BookCreatureListDto
   - `RingMapper` — Ring ↔ RingDto
   - `MagicCityMapper` — MagicCity ↔ MagicCityDto
   - `CoordinatesMapper` — Coordinates ↔ CoordinatesDto
3. Рефакторить `BookCreatureService` — использовать мапперы и делегировать координаты `CoordinateService`

**Новые файлы:**
- `src/main/java/com/itmo/lab2/service/CoordinateService.java`
- `src/main/java/com/itmo/lab2/mapper/BookCreatureMapper.java`
- `src/main/java/com/itmo/lab2/mapper/RingMapper.java`
- `src/main/java/com/itmo/lab2/mapper/MagicCityMapper.java`
- `src/main/java/com/itmo/lab2/mapper/CoordinatesMapper.java`

---

## Issue #4 — Получение ID через рефлексию в BaseRepository.delete()

**Проблема:** `BaseRepository.delete(T entity)` использует рефлексию (`entityClass.getDeclaredMethod("getId").invoke(entity)`) для получения ID, что называется "кринж".

**Файл:** `src/main/java/com/itmo/lab2/repository/BaseRepository.java:47-61`

**Решение:** Заменить на:
```java
public void delete(T entity) {
    T managed = em.contains(entity) ? entity : em.merge(entity);
    em.remove(managed);
}
```
Удалить метод `getId()` и импорт `java.lang.reflect`.

---

## Issue #5 — page и size не валидируются, возможны отрицательные значения

**Проблема:** Параметры `page` и `size` в `@RequestParam` не имеют валидации.

**Файлы:**
- `MagicCityController.java:61-62` — page, size
- `RingController.java:43-44` — page, size
- `BookCreatureController.java:85-86` — page, size
- Также в delete-методах, которые принимают page/size

**Решение:** Добавить `@Min(value = 1, message = "...")` к параметрам `page` и `size` во всех контроллерах. Нужно добавить импорт `jakarta.validation.constraints.Min`.

---

## Issue #6 — Опасная штука: WebSocket ALLOWED_ORIGINS = {"*"}

**Проблема:** `WebSocketConfig.java:24` — `private static final String[] ALLOWED_ORIGINS = {"*"}` позволяет соединение с любого домена.

**Файл:** `src/main/java/com/itmo/lab2/config/WebSocketConfig.java`

**Решение:** Заменить на конкретный origin, например `{"http://localhost:8080"}`.

---

## Issue #7 — Связь при редактировании меняется (обнуляется)

**Проблема:** `BookCreatureController.editForm()` обнуляет `creatureLocationId` и `ringId` (строки 221-222), что разрывает существующую связь при открытии формы редактирования.

**Файл:** `src/main/java/com/itmo/lab2/controller/BookCreatureController.java:210-230`

**Решение:**
1. Добавить поля `creatureLocationId` и `ringId` в `BookCreatureListDto`
2. Заполнить их в `toListDto()` из entity
3. В `editForm()` установить `form.setCreatureLocationId(dto.getCreatureLocationId())` и `form.setRingId(dto.getRingId())` вместо `null`

---

## Issue #8 — Использовать MapStruct для маппинга

**Решение:** Реализовано вместе с Issue #3 (создание MapStruct-мапперов и их использование в сервисах).

---

## build.gradle — добавление MapStruct

Добавить:
```gradle
implementation 'org.mapstruct:mapstruct:1.5.5.Final'
annotationProcessor 'org.mapstruct:mapstruct-processor:1.5.5.Final'
```

---

## Порядок реализации

1. build.gradle — MapStruct зависимость
2. BaseRepository.java — fix #4
3. WebSocketConfig.java — fix #6
4. BookCreatureListDto.java — добавить поля ID (#7)
5. CoordinateService.java — новый сервис (#3)
6. MapStruct мапперы (4 файла) (#3, #8)
7. BookCreatureService.java — рефакторинг (#3, #7)
8. Контроллеры (3 файла) — fix #1, #2, #5, #7
9. Проверка сборки: `./gradlew compileJava`

---

## Верификация

- `./gradlew compileJava` — компиляция без ошибок
- `./gradlew test` — тесты проходят (или адаптированы под новые сигнатуры)
- Все 8 issue исправлены согласно описанию выше