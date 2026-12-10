package com.itmo.lab2.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.itmo.lab2.dto.ImportCreatureDto;
import com.itmo.lab2.dto.ImportCoordinatesDto;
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
import com.itmo.lab2.exception.EntityNotFoundException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * Сервис импорта существ из JSON-файла.
 * Весь импорт выполняется в одной транзакции: при любой ошибке откатываются все созданные объекты.
 * Транзакция уровня {@code SERIALIZABLE}: при одновременном импорте одного и того же файла
 * (одни и те же имена существ) проверка ограничений уникальности бизнес-логики
 * ({@code existsDuplicate/existsByName}) и INSERT выполняются атомарно — победившая транзакция
 * коммитится, конкурирующие получают ошибку сериализации (SQLState 40001) → 409 Conflict,
 * как и при создании существ через форму (см. BookCreatureService).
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

    /**
     * Импортирует существ из загруженного файла.
     * @param file файл с JSON-массивом существ
     * @param user пользователь, запустивший импорт
     * @return результат импорта (количество добавленных, статус, сообщение об ошибке)
     */
    @Transactional(isolation = Isolation.SERIALIZABLE)
    public ImportResult importFromFile(MultipartFile file, User user) {
        String filename = file.getOriginalFilename();
        List<ImportCreatureDto> dtos;
        try {
            dtos = objectMapper.readValue(file.getInputStream(),
                    objectMapper.getTypeFactory().constructCollectionType(List.class, ImportCreatureDto.class));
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
        try {
            for (ImportCreatureDto dto : dtos) {
                createCreatureFromDto(dto);
                imported++;
            }
            saveHistory(user, ImportHistory.Status.SUCCESS, filename, imported, null);
            return new ImportResult(true, imported, "Импорт завершён успешно. Добавлено объектов: " + imported);
        } catch (Exception e) {
            // Транзакция будет откатана автоматически благодаря @Transactional
            saveHistory(user, ImportHistory.Status.FAILED, filename, imported, "Ошибка импорта: " + e.getMessage());
            return new ImportResult(false, imported, "Ошибка импорта: " + e.getMessage());
        }
    }

    private void createCreatureFromDto(ImportCreatureDto dto) {
        // Координаты (обязательные, вложенные)
        Coordinates coords = new Coordinates();
        coords.setX(dto.getCoordinates().getX());
        coords.setY(dto.getCoordinates().getY());
        coords = coordinatesRepository.save(coords);

        BookCreature creature = new BookCreature();
        creature.setName(dto.getName());
        creature.setCoordinates(coords);
        creature.setCreationDate(dto.getCreationDate() != null ? dto.getCreationDate() : LocalDate.now());
        creature.setAge(dto.getAge());
        creature.setAttackLevel(dto.getAttackLevel());
        creature.setDefenseLevel(dto.getDefenseLevel());

        if (dto.getCreatureType() != null && !dto.getCreatureType().isBlank()) {
            creature.setCreatureType(BookCreatureType.valueOf(dto.getCreatureType()));
        }

        if (dto.getCreatureLocationId() != null) {
            MagicCity city = magicCityRepository.findById(dto.getCreatureLocationId());
            if (city == null) {
                throw new EntityNotFoundException("Город с id=" + dto.getCreatureLocationId() + " не найден");
            }
            creature.setCreatureLocation(city);
        }

        if (dto.getRingId() != null) {
            Ring ring = ringRepository.findById(dto.getRingId());
            if (ring == null) {
                throw new EntityNotFoundException("Кольцо с id=" + dto.getRingId() + " не найдено");
            }
            creature.setRing(ring);
        }

        creatureRepository.save(creature);
    }

    private List<String> validateDtos(List<ImportCreatureDto> dtos) {
        List<String> errors = new ArrayList<>();
        for (int i = 0; i < dtos.size(); i++) {
            ImportCreatureDto dto = dtos.get(i);
            String prefix = "Запись #" + (i + 1) + ": ";

            if (dto.getName() == null || dto.getName().trim().isEmpty()) {
                errors.add(prefix + "имя не может быть пустым");
            } else {
                // Программное ограничение: существо с такими же всеми полями не должно существовать
                BookCreatureType type = null;
                if (dto.getCreatureType() != null) {
                    try {
                        type = BookCreatureType.valueOf(dto.getCreatureType());
                    } catch (IllegalArgumentException e) {
                        // Ошибка неверного типа уже добавлена ниже
                    }
                }
                if (creatureRepository.existsDuplicate(
                        dto.getName(),
                        dto.getCoordinates() != null ? dto.getCoordinates().getX() : null,
                        dto.getCoordinates() != null ? dto.getCoordinates().getY() : null,
                        dto.getAge(),
                        type,
                        dto.getCreatureLocationId(),
                        dto.getAttackLevel(),
                        dto.getDefenseLevel(),
                        dto.getRingId())) {
                    errors.add(prefix + "существо с такими же всеми полями уже существует");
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
            // Проверка существования связанных объектов (город и кольцо)
            if (dto.getCreatureLocationId() != null) {
                if (magicCityRepository.findById(dto.getCreatureLocationId()) == null) {
                    errors.add(prefix + "город с id=" + dto.getCreatureLocationId() + " не найден");
                }
            }
            if (dto.getRingId() != null) {
                if (ringRepository.findById(dto.getRingId()) == null) {
                    errors.add(prefix + "кольцо с id=" + dto.getRingId() + " не найдено");
                }
            }
            if (dto.getDefenseLevel() != null && dto.getDefenseLevel() <= 0) {
                errors.add(prefix + "уровень защиты должен быть больше 0");
            }
        }
        return errors;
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
