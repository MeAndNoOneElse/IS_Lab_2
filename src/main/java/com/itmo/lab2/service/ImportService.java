package com.itmo.lab2.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.MapperFeature;
import com.fasterxml.jackson.core.JsonParser;
import com.itmo.lab2.dto.ImportCreatureDto;
import com.itmo.lab2.dto.ImportMagicCityDto;
import com.itmo.lab2.dto.ImportRingDto;
import com.itmo.lab2.entity.BookCreature;
import com.itmo.lab2.entity.Coordinates;
import com.itmo.lab2.entity.ImportHistory;
import com.itmo.lab2.entity.MagicCity;
import com.itmo.lab2.entity.Ring;
import com.itmo.lab2.entity.User;
import com.itmo.lab2.entity.BookCreatureType;
import com.itmo.lab2.repository.BookCreatureRepository;
import com.itmo.lab2.repository.CoordinatesRepository;
import com.itmo.lab2.repository.ImportHistoryRepository;
import com.itmo.lab2.repository.MagicCityRepository;
import com.itmo.lab2.repository.RingRepository;
import com.itmo.lab2.repository.UserRepository;
import com.itmo.lab2.exception.ConcurrencyFailures;
import com.itmo.lab2.exception.ConflictException;
import com.itmo.lab2.exception.ValidationException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Сервис импорта существ из JSON-файла.
 * <p>
 * Разбор файла, валидация, создание существ и запись истории импорта выполняются
 * в одной транзакции уровня {@code SERIALIZABLE} (см. {@link #importFromFile}):
 * при ошибке создания откатываются все созданные объекты. Одновременные HTTP-запросы
 * импорта дополнительно сериализует {@code ImportLockFilter}: пока идёт первый
 * запрос, остальные получают {@code 409 Conflict} ещё до сервиса, независимо от
 * того, одинаковые или разные сущности содержат параллельные файлы. Конфликты
 * сериализации внутри транзакции также превращаются для клиента в {@code 409 Conflict},
 * как и при создании существ через форму (см. BookCreatureService). Запись о неудачном
 * импорте делается после отката отдельной транзакцией репозитория истории:
 * внутри откатываемой транзакции это было невозможно (транзакция уже aborted,
 * и повторный INSERT маскировал исходный конфликт ошибкой 500).
 */
@Service
public class ImportService {

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private BookCreatureRepository creatureRepository;

    @Autowired
    private CoordinatesRepository coordinatesRepository;

    @Autowired
    private MagicCityRepository magicCityRepository;

    @Autowired
    private RingRepository ringRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ImportHistoryRepository historyRepository;

    @Autowired
    private PlatformTransactionManager transactionManager;

    /**
     * Импортирует существ из загруженного файла.
     * <p>
     * Параллельные импорты обрабатываются как конкурирующие транзакции: первая
     * зафиксированная транзакция создаёт существ и запись {@code SUCCESS} в истории,
     * остальные откатываются целиком (ни одно существо не создаётся), записывают
     * {@code FAILED} отдельной транзакцией и получают {@code 409 Conflict}.
     *
     * @param file файл с JSON-массивом существ
     * @param user пользователь, запустивший импорт
     * @return результат импорта (количество добавленных, статус, сообщение об ошибке);
     *         при конфликте сериализации выбрасывается {@link ConflictException} (409)
     */
    public ImportResult importFromFile(MultipartFile file, User user) {
        String filename = file.getOriginalFilename();

        // Вся операция импорта (разбор, валидация, создание существ, запись истории)
        // выполняется в одной SERIALIZABLE-транзакции. Одновременно идущие
        // HTTP-запросы сериализует ImportLockFilter (advisory-lock на весь запрос):
        // обрабатывается только первый, остальные получают 409 ещё до сервиса.
        TransactionTemplate template = new TransactionTemplate(transactionManager);
        template.setIsolationLevel(TransactionDefinition.ISOLATION_SERIALIZABLE);
        try {
            return template.execute(status -> {
                List<ImportCreatureDto> dtos;
                try (InputStream input = file.getInputStream()) {
                    dtos = objectMapper.copy().disable(MapperFeature.ALLOW_COERCION_OF_SCALARS).readerFor(
                            objectMapper.getTypeFactory().constructCollectionType(List.class, ImportCreatureDto.class))
                            .with(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
                            .with(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
                            .with(DeserializationFeature.FAIL_ON_NUMBERS_FOR_ENUMS)
                            .with(JsonParser.Feature.STRICT_DUPLICATE_DETECTION)
                            .without(DeserializationFeature.ACCEPT_FLOAT_AS_INT)
                            .readValue(input);
                } catch (IOException e) {
                    saveHistory(user, ImportHistory.Status.FAILED, filename, 0, "Ошибка чтения файла: " + e.getMessage());
                    return new ImportResult(false, 0, "Ошибка чтения файла: " + e.getMessage());
                }

                List<String> errors = validateDtos(dtos);
                if (!errors.isEmpty()) {
                    String errorMsg = "Ошибки валидации: " + String.join("; ", errors);
                    saveHistory(user, ImportHistory.Status.FAILED, filename, 0, errorMsg);
                    return new ImportResult(false, 0, errorMsg);
                }

                int imported = 0;
                Map<String, MagicCity> cities = new HashMap<>();
                Map<String, Ring> rings = new HashMap<>();
                for (ImportCreatureDto dto : dtos) {
                    createCreatureFromDto(dto, cities, rings);
                    imported++;
                }
                saveHistory(user, ImportHistory.Status.SUCCESS, filename, imported, null);
                return new ImportResult(true, imported, "Импорт завершён успешно. Добавлено объектов: " + imported);
            });
        } catch (RuntimeException e) {
            // Транзакция импорта уже откатилась шаблоном. Историю неудачи пишем
            // отдельной транзакцией репозитория: внутри откатываемой транзакции
            // это невозможно (PostgreSQL: current transaction is aborted).
            try {
                saveHistory(user, ImportHistory.Status.FAILED, filename, 0, "Ошибка импорта: " + e.getMessage());
            } catch (RuntimeException ignored) {
                // Не маскируем исходную ошибку ошибкой записи истории.
            }
            if (e instanceof ConflictException conflict) {
                throw conflict;
            }
            if (ConcurrencyFailures.isConflict(e)) {
                throw new ConflictException("Импорт отклонён: параллельная операция уже выполнена "
                        + "(ошибка сериализации), дублирующиеся существа не созданы. "
                        + "Обновите страницу и повторите при необходимости.");
            }
            if (e instanceof ValidationException) {
                return new ImportResult(false, 0, "Ошибка импорта: " + e.getMessage());
            }
            throw e;
        }
    }

    private void createCreatureFromDto(ImportCreatureDto dto, Map<String, MagicCity> cities,
                                       Map<String, Ring> rings) {
        // Координаты (обязательные, вложенные)
        Coordinates coords = new Coordinates();
        coords.setX(dto.getCoordinates().getX());
        coords.setY(dto.getCoordinates().getY());
        coords = coordinatesRepository.save(coords);

        BookCreature creature = new BookCreature();
        creature.setName(dto.getName());
        creature.setCoordinates(coords);
        creature.setCreationDate(LocalDate.now());
        creature.setAge(dto.getAge());
        creature.setAttackLevel(dto.getAttackLevel());
        creature.setDefenseLevel(dto.getDefenseLevel());

        if (dto.getCreatureType() != null && !dto.getCreatureType().isBlank()) {
            creature.setCreatureType(BookCreatureType.valueOf(dto.getCreatureType()));
        }

        creature.setCreatureLocation(resolveCity(dto.getCreatureLocation(), cities));
        creature.setRing(resolveRing(dto.getRing(), rings));

        creatureRepository.save(creature);
    }

    private List<String> validateDtos(List<ImportCreatureDto> dtos) {
        List<String> errors = new ArrayList<>();
        if (dtos == null || dtos.isEmpty()) {
            errors.add("файл должен содержать непустой массив существ");
            return errors;
        }
        Set<String> names = new HashSet<>();
        for (int i = 0; i < dtos.size(); i++) {
            ImportCreatureDto dto = dtos.get(i);
            String prefix = "Запись #" + (i + 1) + ": ";
            if (dto == null) {
                errors.add(prefix + "существо не может быть null");
                continue;
            }

            if (dto.getName() == null || dto.getName().isBlank() || dto.getName().length() > 255) {
                errors.add(prefix + "имя должно содержать от 1 до 255 символов и не состоять из пробелов");
            } else {
                if (!names.add(dto.getName()) || creatureRepository.existsByName(dto.getName())) {
                    errors.add(prefix + "существо с таким именем уже существует");
                }
            }
            if (dto.getAge() == null || dto.getAge() <= 0) {
                errors.add(prefix + "возраст должен быть больше 0");
            }
            if (dto.getAttackLevel() == null || dto.getAttackLevel() <= 0) {
                errors.add(prefix + "уровень атаки должен быть больше 0");
            }
            if (dto.getCoordinates() == null) {
                errors.add(prefix + "координаты не могут быть null");
            } else {
                if (dto.getCoordinates().getX() == null || dto.getCoordinates().getX() <= 0) {
                    errors.add(prefix + "координата X должна быть больше 0");
                }
                if (dto.getCoordinates().getY() == null || dto.getCoordinates().getY() <= 0) {
                    errors.add(prefix + "координата Y должна быть больше 0");
                }
            }
            if (dto.getCreatureType() != null) {
                try {
                    BookCreatureType.valueOf(dto.getCreatureType());
                } catch (IllegalArgumentException e) {
                    errors.add(prefix + "недопустимый тип существа: " + dto.getCreatureType());
                }
            }
            if (dto.getDefenseLevel() != null
                    && (!Float.isFinite(dto.getDefenseLevel()) || dto.getDefenseLevel() <= 0)) {
                errors.add(prefix + "уровень защиты должен быть больше 0");
            }
        }
        return errors;
    }

    private Ring resolveRing(ImportRingDto dto, Map<String, Ring> rings) {
        if (dto == null) return null;
        requireName(dto.getName(), "кольца");
        Ring ring = rings.get(dto.getName());
        if (ring == null) {
            List<Ring> matches = ringRepository.findByName(dto.getName());
            if (matches.size() > 1) {
                throw new ValidationException("Неоднозначное имя кольца: " + dto.getName());
            }
            ring = matches.isEmpty() ? new Ring() : matches.get(0);
            ring.setName(dto.getName());
        }
        if (dto.hasPower()) ring.setPower(dto.getPower());
        if (ring.getPower() != null && ring.getPower() <= 0) {
            throw new ValidationException("Сила кольца должна быть больше 0");
        }
        ring = ringRepository.save(ring);
        rings.put(dto.getName(), ring);
        return ring;
    }

    private MagicCity resolveCity(ImportMagicCityDto dto, Map<String, MagicCity> cities) {
        if (dto == null) return null;
        requireName(dto.getName(), "города");
        if (!dto.getName().matches("^[A-Za-zА-Яа-яЁё\\s\\-]+$")) {
            throw new ValidationException("Название города может содержать только буквы, пробелы и дефисы");
        }
        MagicCity city = cities.get(dto.getName());
        if (city == null) {
            List<MagicCity> matches = magicCityRepository.findByName(dto.getName());
            if (matches.size() > 1) {
                throw new ValidationException("Неоднозначное имя города: " + dto.getName());
            }
            city = matches.isEmpty() ? new MagicCity() : matches.get(0);
            city.setName(dto.getName());
        }
        if (dto.has("area")) city.setArea(dto.getArea());
        if (dto.has("population")) city.setPopulation(dto.getPopulation());
        if (dto.has("governor")) city.setGovernor(dto.getGovernor());
        if (dto.has("capital")) city.setCapital(dto.getCapital());
        if (dto.has("populationDensity")) city.setPopulationDensity(dto.getPopulationDensity());
        if (dto.has("establishmentDate")) {
            city.setEstablishmentDate(dto.getEstablishmentDate() == null ? null
                    : java.sql.Date.valueOf(dto.getEstablishmentDate()));
        }
        if (city.getArea() == null || !Float.isFinite(city.getArea()) || city.getArea() <= 0
                || city.getPopulation() == null || city.getPopulation() <= 0
                || city.getPopulationDensity() == null || !Double.isFinite(city.getPopulationDensity())
                || city.getPopulationDensity() <= 0 || city.getGovernor() == null || city.getCapital() == null) {
            throw new ValidationException("Город '" + dto.getName() + "': обязательны area > 0, population > 0, "
                    + "populationDensity > 0, governor и capital (null недопустим)");
        }
        city = magicCityRepository.save(city);
        cities.put(dto.getName(), city);
        return city;
    }

    private void requireName(String name, String object) {
        if (name == null || name.isBlank() || name.length() > 255) {
            throw new ValidationException("Имя " + object + " должно содержать от 1 до 255 символов и не состоять из пробелов");
        }
    }

    private void saveHistory(User user, ImportHistory.Status status, String filename, Integer count, String errorMessage) {
        ImportHistory history = new ImportHistory(user, status, filename, count, errorMessage);
        historyRepository.save(history);
    }

    /**
     * Результат импорта.
     */
    public static class ImportResult {
        private final boolean success;
        private final int importedCount;
        private final String message;

        public ImportResult(boolean success, int importedCount, String message) {
            this.success = success;
            this.importedCount = importedCount;
            this.message = message;
        }

        public boolean isSuccess() {
            return success;
        }

        public int getImportedCount() {
            return importedCount;
        }

        public String getMessage() {
            return message;
        }
    }
}
