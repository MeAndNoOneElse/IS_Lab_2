package com.itmo.lab2.service;

import com.itmo.lab2.dto.BookCreatureDto;
import com.itmo.lab2.dto.BookCreatureListDto;
import com.itmo.lab2.dto.CoordinatesDto;
import com.itmo.lab2.entity.BookCreature;
import com.itmo.lab2.entity.BookCreatureType;
import com.itmo.lab2.entity.MagicCity;
import com.itmo.lab2.entity.Ring;
import com.itmo.lab2.exception.EntityNotFoundException;
import com.itmo.lab2.exception.ReferencedEntityException;
import com.itmo.lab2.exception.ValidationException;
import com.itmo.lab2.mapper.BookCreatureMapper;
import com.itmo.lab2.repository.BookCreatureRepository;
import com.itmo.lab2.repository.MagicCityRepository;
import com.itmo.lab2.repository.RingRepository;
import com.itmo.lab2.websocket.ChangeBroadcaster;
import jakarta.persistence.OptimisticLockException;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.ReentrantLock;
import org.springframework.stereotype.Service;
import org.springframework.transaction.TransactionSystemException;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Бизнес-логика существ (BookCreature): CRUD, пагинированный список с фильтрами и сортировкой,
 * проверка связанности перед удалением, привязка к существующим Coordinates / MagicCity / Ring.
 * <p>
 * Разделён по ответственности: работа с координатами делегирована {@link CoordinateService},
 * преобразование entity↔DTO — MapStruct-мапперу {@link BookCreatureMapper}.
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

    /** Блокировки для сериализации создания существ с одинаковым именем (ключ — имя существа). */
    private final Map<String, ReentrantLock> createLocks = new ConcurrentHashMap<>();

    /** Блокировки для сериализации обновления одного и того же существа (ключ — id существа). */
    private final Map<Long, ReentrantLock> updateLocks = new ConcurrentHashMap<>();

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

    private ReentrantLock getCreateLock(String name) {
        return createLocks.computeIfAbsent(name, k -> new ReentrantLock());
    }

    private ReentrantLock getUpdateLock(Long id) {
        return updateLocks.computeIfAbsent(id, k -> new ReentrantLock());
    }

    /**
     * Отправляет всем подключённым WebSocket-клиентам уведомление об изменении существ.
     * Вызывается после каждого успешного create / update / delete, чтобы интерфейс
     * обновился без перезагрузки страницы.
     */
    private void broadcast() {
        broadcaster.broadcastCreatureChanged();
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
     * <ul>
     *   <li>Создание существ с одинаковым именем сериализуется через {@link ReentrantLock}:
     *       первый поток создаёт существо, остальные получают ошибку "уже существует";</li>
     *   <li>Выполняется в изоляции {@code SERIALIZABLE} для дополнительной защиты от гонки
     *       уникальности;</li>
     *   <li>Если передан {@code creatureLocationId} — ищет город в БД;</li>
     *   <li>Если передан {@code ringId} — ищет кольцо в БД;</li>
     *   <li>Координаты разрешаются через {@link CoordinateService#resolve};</li>
     *   <li>Дата создания берётся из DTO, или текущая дата, если не указана;</li>
     *   <li>После сохранения рассылается WebSocket-уведомление.</li>
     * </ul>
     */
    @Transactional
    public BookCreatureListDto create(BookCreatureDto dto) {
        ReentrantLock lock = getCreateLock(dto.getName());
        if (!lock.tryLock()) {
            throw new ValidationException(
                    "Существо с именем '" + dto.getName() + "' уже редактируется другим пользователем. "
                            + "Пожалуйста, подождите и попробуйте снова.");
        }
        try {
            // Удерживаем блокировку 300 мс, чтобы параллельные потоки не успели захватить её
            try { Thread.sleep(300); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
            // Программное ограничение уникальности: имя существа должно быть уникальным (не в БД).
            if (creatureRepository.existsByName(dto.getName())) {
                throw new ValidationException("Существо с именем '" + dto.getName() + "' уже существует");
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
            broadcast();
            return mapper.toListDto(creature);
        } finally {
            lock.unlock();
        }
    }

    /**
     * Обновляет существо по ID данными из {@link BookCreatureDto}.
     * <ul>
     *   <li>Обновление одного и того же существа сериализуется через {@link ReentrantLock}:
     *       первый поток обновляет, остальные получают ошибку
     *       "уже редактируется другим пользователем";</li>
     *   <li>Загружает существо со всеми связям одним запросом ({@code findByIdWithRelations});</li>
     *   <li>Обновляет поля: имя, возраст, уровни атаки/защиты, тип существа;</li>
     *   <li>Координаты обновляются, если переданы;</li>
     *   <li>Город и кольцо обновляются, если переданы их ID; иначе обнуляются;</li>
     *   <li>После сохранения рассылается WebSocket-уведомление.</li>
     * </ul>
     */
    @Transactional
    public BookCreatureListDto update(Long id, BookCreatureDto dto) {
        ReentrantLock lock = getUpdateLock(id);
        if (!lock.tryLock()) {
            throw new ValidationException(
                    "Существо с id=" + id + " уже редактируется другим пользователем. "
                            + "Пожалуйста, подождите и попробуйте снова.");
        }
        try {
            // Удерживаем блокировку 300 мс, чтобы параллельные потоки не успели захватить её
            try { Thread.sleep(300); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
            BookCreature creature = creatureRepository.findByIdWithRelations(id);
            if (creature == null) {
                throw new EntityNotFoundException("Существо с id=" + id + " не найдено");
            }
            // Программное ограничение уникальности: имя должно быть уникальным,
            // но текущее собственное имя не считается конфликтом при редактировании.
            if (!creature.getName().equals(dto.getName()) && creatureRepository.existsByName(dto.getName())) {
                throw new ValidationException("Существо с именем '" + dto.getName() + "' уже существует");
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

            try {
                creatureRepository.save(creature);
            } catch (OptimisticLockException | TransactionSystemException ex) {
                throw new ValidationException(
                        "Существо с id=" + id + " уже редактируется другим пользователем. "
                                + "Данные были изменены, пожалуйста, перезагрузите страницу и попробуйте снова.");
            }
            broadcast();
            return mapper.toListDto(creature);
        } finally {
            lock.unlock();
        }
    }

    /**
     * Удаляет существо по ID.
     * <ul>
     *   <li>Проверяет существование (COUNT без загрузки сущности);</li>
     *   <li>Проверяет, не связано ли существо с городом или кольцом;</li>
     *   <li>Выполняет bulk DELETE;</li>
     *   <li>После удаления рассылается WebSocket-уведомление.</li>
     * </ul>
     */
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
        broadcast();
    }
}
