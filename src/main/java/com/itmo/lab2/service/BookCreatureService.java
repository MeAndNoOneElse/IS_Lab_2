package com.itmo.lab2.service;

import com.itmo.lab2.dto.BookCreatureDto;
import com.itmo.lab2.dto.BookCreatureListDto;
import com.itmo.lab2.dto.CoordinatesDto;
import com.itmo.lab2.entity.BookCreature;
import com.itmo.lab2.entity.BookCreatureType;
import com.itmo.lab2.entity.MagicCity;
import com.itmo.lab2.entity.Ring;
import com.itmo.lab2.exception.ConflictException;
import com.itmo.lab2.exception.EntityNotFoundException;
import com.itmo.lab2.exception.ReferencedEntityException;
import com.itmo.lab2.exception.ValidationException;
import com.itmo.lab2.mapper.BookCreatureMapper;
import com.itmo.lab2.repository.BookCreatureRepository;
import com.itmo.lab2.repository.MagicCityRepository;
import com.itmo.lab2.repository.RingRepository;
import com.itmo.lab2.websocket.ChangeBroadcaster;
import java.time.LocalDate;
import java.util.List;
import org.springframework.stereotype.Service;import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Бизнес-логика существ (BookCreature): CRUD, пагинированный список с фильтрами и сортировкой,
 * проверка связанности перед удалением, привязка к существующим Coordinates / MagicCity / Ring.
 * <p>
 * Изоляция транзакций — {@code SERIALIZABLE} для методов create/update/delete,
 * чтобы защитить от гонки при параллельном доступе. Уникальность имени защищается
 * проверкой {@code existsByName()} внутри транзакции + уровнем изоляции SERIALIZABLE.
 * <p>
 * Оптимистическая блокировка по полю {@code version} (@Version в сущности)
 * защищает от потери обновлений: при параллельном редактировании одной сущности
 * вторая транзакция получит OptimisticLockException при коммите, что приводит к 409.
 */
@Service
@Transactional
public class BookCreatureService {

    private final BookCreatureRepository creatureRepository;
    private final CoordinateService coordinateService;
    private final MagicCityRepository magicCityRepository;
    private final RingRepository ringRepository;
    private final BookCreatureMapper mapper;
    private final ChangeBroadcaster broadcaster;

    public BookCreatureService(BookCreatureRepository creatureRepository,
                               CoordinateService coordinateService,
                               MagicCityRepository magicCityRepository,
                               RingRepository ringRepository,
                               BookCreatureMapper mapper,
                               ChangeBroadcaster broadcaster) {
        this.creatureRepository = creatureRepository;
        this.coordinateService = coordinateService;
        this.magicCityRepository = magicCityRepository;
        this.ringRepository = ringRepository;
        this.mapper = mapper;
        this.broadcaster = broadcaster;
    }

    /**
     * Отправляет уведомление WebSocket-клиентам только после коммита транзакции.
     * Необходимо при SERIALIZABLE, так как коммит может завершиться ошибкой,
     * и тогда уведомлять клиентов не надо.
     */
    private void broadcastAfterCommit() {
        TransactionSynchronizationManager.registerSynchronization(
                new TransactionSynchronization() {
                    @Override
                    public void afterCommit() {
                        broadcaster.broadcastCreatureChanged();
                    }
                });
    }

    /**
     * Возвращает страницу существ с применённой пагинацией, сортировкой и фильтрами.
     * Параметры: page, size, sortColumn, sortDir, filterColumn, filterValue,
     * maxDistance, creationFrom, creationTo, creatureLocationId, ringId.
     */
    public List<BookCreatureListDto> findPaged(int page, int size,
                                               String sortColumn, String sortDir,
                                               String filterColumn, String filterValue,
                                               String maxDistance,
                                               String creationFrom, String creationTo,
                                               String creatureLocationId, String ringId) {
        List<BookCreature> entities = creatureRepository.findPaged(page, size, sortColumn, sortDir,
                filterColumn, filterValue, maxDistance, creationFrom, creationTo,
                creatureLocationId, ringId);
        return entities.stream().map(mapper::toListDto).toList();
    }

    /**
     * Возвращает общее количество существ, удовлетворяющих фильтрам (нужно для расчёта
     * количества страниц на интерфейсе).
     */
    public long count(String filterColumn, String filterValue, String maxDistance,
                      String creationFrom, String creationTo,
                      String creatureLocationId, String ringId) {
        return creatureRepository.count(filterColumn, filterValue, maxDistance, creationFrom, creationTo,
                creatureLocationId, ringId);
    }

    /**
     * Находит существо по ID и возвращает его в виде {@link BookCreatureListDto}.
     * Бросает {@link EntityNotFoundException}, если существо с таким ID не существует.
     */
    public BookCreatureListDto findById(Long id) {
        BookCreature c = creatureRepository.findById(id);
        if (c == null) {
            throw new EntityNotFoundException("Существо с id=" + id + " не найдено");
        }
        return mapper.toListDto(c);
    }

    /**
     * Создаёт нового существа из {@link BookCreatureDto}.
     * Выполняется в изоляции {@code SERIALIZABLE} для защиты от гонки уникальности
     * имени при параллельном создании.
     */
    @Transactional(isolation = Isolation.SERIALIZABLE)
    public BookCreatureListDto create(BookCreatureDto dto) {
        // Синхронизация по имени существа prevents race condition при параллельном
        // создании существ с одинаковым именем. Без UNIQUE constraint в БД,
        // SERIALIZABLE изоляция не предотвращает фантомное чтение для новых записей,
        // поэтому используется приложенная блокировка.
        synchronized (dto.getName().intern()) {
            // Программное ограничение уникальности: имя существа должно быть уникальным (не в БД).
            if (creatureRepository.existsByName(dto.getName())) {
                throw new ConflictException("Существо с именем '" + dto.getName() + "' уже existentes");
            }
        BookCreature creature = mapper.toEntity(dto);
        creature.setName(dto.getName());
        creature.setAge(dto.getAge());
        creature.setAttackLevel(dto.getAttackLevel());
        creature.setDefenseLevel(dto.getDefenseLevel());
        creature.setCreationDate(dto.getCreationDate() != null ? dto.getCreationDate() : LocalDate.now());

        creature.setCoordinates(coordinateService.resolve(dto.getCoordinates()));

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
                throw new EntityNotFoundException("Кольцо с id=" + dto.getRingId() + " не найден");
            }
            creature.setRing(ring);
        }

        creatureRepository.save(creature);
        broadcastAfterCommit();
        return mapper.toListDto(creature);
        }
    }

    /**
     * Обновляет существо по ID данными из {@link BookCreatureDto}.
     * Выполняется в изоляции {@code SERIALIZABLE}.
     * Версия (@Version) проверяется явно, чтобы отсечь правку на устаревших данных:
     * если версия из формы не совпадает с версией в БД — бросается ConflictException (409).
     * При коммите EclipseLink выполняет UPDATE ... WHERE version = ?, и при рассинхроне
     * versions (другая транзакция уже обновила строку) получаем 0 затронутых строк,
     * что приводит к OptimisticLockException → 409.
     */
    @Transactional(isolation = Isolation.SERIALIZABLE)
    public BookCreatureListDto update(Long id, BookCreatureDto dto) {
        BookCreature creature = creatureRepository.findByIdWithRelations(id);
        if (creature == null) {
            throw new EntityNotFoundException("Существо с id=" + id + " не найдено");
        }
        if (dto.getVersion() == null) {
            throw new ValidationException("Не передана версия записи (поле version)");
        }
        if (!dto.getVersion().equals(creature.getVersion())) {
            throw new ConflictException("Существо id=" + id + " уже изменено другим пользователем. "
                    + "Откройте форму заново и повторите правку.");
        }
        if (!creature.getName().equals(dto.getName()) && creatureRepository.existsByName(dto.getName())) {
            throw new ConflictException("Существо с именем '" + dto.getName() + "' уже существует");
        }
        creature.setName(dto.getName());
        creature.setAge(dto.getAge());
        creature.setAttackLevel(dto.getAttackLevel());
        creature.setDefenseLevel(dto.getDefenseLevel());
        String typeCode = dto.getCreatureType() != null ? dto.getCreatureType().getCode() : null;
        creature.setCreatureType(typeCode != null && !typeCode.isBlank()
                ? BookCreatureType.valueOf(typeCode) : null);

        if (dto.getCoordinates() != null) {
            creature.setCoordinates(coordinateService.resolve(dto.getCoordinates()));
        }

        if (dto.getCreatureLocationId() != null) {
            MagicCity city = magicCityRepository.findById(dto.getCreatureLocationId());
            if (city == null) {
                throw new EntityNotFoundException("Город с id=" + dto.getCreatureLocationId() + " не найден");
            }
            creature.setCreatureLocation(city);
        } else {
            creature.setCreatureLocation(null);
        }

        if (dto.getRingId() != null) {
            Ring ring = ringRepository.findById(dto.getRingId());
            if (ring == null) {
                throw new EntityNotFoundException("Кольцо с id=" + dto.getRingId() + " не найден");
            }
            creature.setRing(ring);
        } else {
            creature.setRing(null);
        }

        creatureRepository.save(creature);
        broadcastAfterCommit();
        return mapper.toListDto(creature);
    }

    /**
     * Удаляет существо по ID.
     * Выполняется в изоляции {@code SERIALIZABLE}.
     */
    @Transactional(isolation = Isolation.SERIALIZABLE)
    public void delete(Long id) {
        if (!creatureRepository.existsById(id)) {
            throw new EntityNotFoundException("Существо с id=" + id + " не найдено");
        }
        if (creatureRepository.existsReferencedByOthers(id)) {
            throw new ReferencedEntityException(
                    "Невозможно удалить существо id=" + id
                            + ": оно связано с городом или кольцом. Отсоедините их перед удалением.");
        }
        creatureRepository.deleteById(id);
        broadcastAfterCommit();
    }
}
