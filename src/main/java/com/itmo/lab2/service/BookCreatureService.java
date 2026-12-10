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
import com.itmo.lab2.mapper.BookCreatureMapper;
import com.itmo.lab2.repository.BookCreatureRepository;
import com.itmo.lab2.repository.MagicCityRepository;
import com.itmo.lab2.repository.RingRepository;
import com.itmo.lab2.websocket.ChangeBroadcaster;
import java.time.LocalDate;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * Бизнес-логика существ (BookCreature): CRUD, пагинированный список с фильтрами и сортировкой,
 * проверка связанности перед удалением, привязка к существующим Coordinates / MagicCity / Ring.
 * <p>
 * Защита параллельного доступа (по замечаниям к ЛР):
 * <ul>
 *   <li>никаких локальных блокировок JVM ({@code ReentrantLock}/{@code synchronized}) —
 *       они работают только внутри одного экземпляра приложения; корректность обеспечивают
 *       бизнес-логика и уровень изоляции транзакций;</li>
 *   <li>ограничение уникальности имени — программное (бизнес-логика): проверка
 *       {@code existsByName()} и сохранение выполняются в одной транзакции уровня
 *       {@code SERIALIZABLE}; PostgreSQL SSI отслеживает rw-конфликт по предикату, и
 *       транзакция-«лузер» при коммите получает ошибку сериализации (SQLState 40001),
 *       которая обрабатывается как 409 Conflict;</li>
 *   <li>обновление — блокирующее чтение строки (SELECT ... FOR UPDATE), что предотвращает
 *       lost update; плюс оптимистическая блокировка {@code @Version}: правка на устаревших
 *       данных отсекается сравнением версий, а при коммите EclipseLink выполняет
 *       {@code UPDATE ... WHERE id = ? AND version = ?} и при рассинхроне бросает
 *       OptimisticLockException;</li>
 *   <li>удаление — проверка и удаление выполняются в одной SERIALIZABLE-транзакции после
 *       блокирующего чтения, поэтому race condition между проверкой и удалением отсутствует.</li>
 * </ul>
 * Конфликт сериализации (SQLState 40001/40P01) и OptimisticLockException во всех случаях
 * транслируются в 409 Conflict (см. {@code ConcurrencyFailures} и обработчики исключений).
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
     * Необходимо при SERIALIZABLE, так как коммит может завершиться ошибкой сериализации,
     * и тогда уведомлять клиентов не надо.
     * <p>
     * Если синхронизация транзакции не активна (юнит-тесты вне Spring-контекста),
     * уведомление отправляется напрямую.
     */
    private void broadcastAfterCommit() {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(
                    new TransactionSynchronization() {
                        @Override
                        public void afterCommit() {
                            broadcaster.broadcastCreatureChanged();
                        }
                    });
        } else {
            broadcaster.broadcastCreatureChanged();
        }
    }

    /**
     * Возвращает страницу существ с применённой пагинацией, сортировкой и фильтрами.
     * Параметры: page, size, sortColumn, sortDir, filterColumn, filterValue,
     * maxDistance, creationFrom, creationTo, creatureLocationId, ringId.
     */
    @Transactional(readOnly = true)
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
    @Transactional(readOnly = true)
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
    @Transactional(readOnly = true)
    public BookCreatureListDto findById(Long id) {
        BookCreature c = creatureRepository.findById(id);
        if (c == null) {
            throw new EntityNotFoundException("Существо с id=" + id + " не найдено");
        }
        return mapper.toListDto(c);
    }

    /**
     * Создаёт нового существа из {@link BookCreatureDto}.
     * <p>
     * Проверка уникальности имени (программное ограничение, не в БД) и INSERT выполняются
     * в одной транзакции уровня {@code SERIALIZABLE}. При параллельной попытке создать
     * существо с тем же именем обе транзакции прочитают пустой результат
     * {@code existsByName()}, но SSI-механизм PostgreSQL обнаружит rw-конфликт по предикату
     * этого чтения: первая зафиксированная транзакция коммитится, остальные при коммите
     * получают ошибку сериализации (SQLState 40001) → 409 Conflict.
     * Никаких JVM-блокировок ({@code synchronized}/{@code ReentrantLock}) не используется:
     * они защищали бы только внутри одного экземпляра приложения.
     */
    @Transactional(isolation = Isolation.SERIALIZABLE)
    public BookCreatureListDto create(BookCreatureDto dto) {
        // Программное ограничение уникальности имени существа (не в БД).
        if (creatureRepository.existsByName(dto.getName())) {
            throw new ConflictException("Существо с именем '" + dto.getName() + "' уже существует");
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
                throw new EntityNotFoundException("Кольцо с id=" + dto.getRingId() + " не найдено");
            }
            creature.setRing(ring);
        }

        creatureRepository.save(creature);
        broadcastAfterCommit();
        return mapper.toListDto(creature);
    }

    /**
     * Обновляет существо по ID данными из {@link BookCreatureDto}.
     * <p>
     * Сначала выполняется блокирующее чтение строки ({@code SELECT ... FOR UPDATE}):
     * параллельные правки одной и той же записи выстраиваются в очередь по строке-
     * блокировке БД, поэтому lost update невозможен. После коммита первой транзакции
     * остальные получают ошибку сериализации (SQLState 40001) → 409 Conflict.
     * <p>
     * Версия ({@code @Version}) проверяется явно, если клиент передал её (веб-форма хранит
     * её в скрытом поле): правка на устаревших данных отсекается с 409. Если версия не
     * передана (API/JMeter), защита остаётся на уровне ORM и БД: EclipseLink выполняет
     * {@code UPDATE ... WHERE id = ? AND version = ?} — при рассинхроне версий 0 затронутых
     * строк дают OptimisticLockException, а при конкурирующем коммите под SERIALIZABLE
     * возникает ошибка сериализации 40001. В обоих случаях — 409 Conflict.
     */
    @Transactional(isolation = Isolation.SERIALIZABLE)
    public BookCreatureListDto update(Long id, BookCreatureDto dto) {
        // Блокирующее чтение: параллельные обновления и удаления этой строки serialized
        // блокировкой строки БД (работает и между отдельными экземплярами приложения).
        BookCreature creature = creatureRepository.findByIdForUpdate(id);
        if (creature == null) {
            throw new EntityNotFoundException("Существо с id=" + id + " не найдено");
        }
        // Опциональная явная проверка версии из формы (отсечь правку на устаревших данных).
        if (dto.getVersion() != null && !dto.getVersion().equals(creature.getVersion())) {
            throw new ConflictException("Существо id=" + id + " уже изменено другим пользователем. "
                    + "Откройте форму заново и повторите правку.");
        }
        if (!java.util.Objects.equals(creature.getName(), dto.getName())
                && creatureRepository.existsByName(dto.getName())) {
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
                throw new EntityNotFoundException("Кольцо с id=" + dto.getRingId() + " не найдено");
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
     * <p>
     * Проверка связанности и удаление выполняются в одной SERIALIZABLE-транзакции, причём
     * перед проверкой строка блокируется блокирующим чтением ({@code SELECT ... FOR UPDATE}).
     * Это устраняет race condition между проверкой и удалением: параллельная транзакция,
     * привязывающая кольцо/город к этому существу или удаляющая его, блокируется на строке
     * до конца нашей транзакции, а после коммита первой транзакции получает ошибку
     * сериализации (SQLState 40001) → 409 Conflict.
     */
    @Transactional(isolation = Isolation.SERIALIZABLE)
    public void delete(Long id) {
        // Блокирующее чтение: закрывает и «существо исчезло» (параллельное удаление),
        // и «существо связали с городом/кольцом» (параллельное обновление).
        BookCreature creature = creatureRepository.findByIdForUpdate(id);
        if (creature == null) {
            throw new EntityNotFoundException("Существо с id=" + id + " не найдено");
        }
        if (creatureRepository.existsReferencedByOthers(id)) {
            throw new ReferencedEntityException(
                    "Невозможно удалить существо id=" + id
                            + ": оно связано с городом или кольцом. Отсоедините их перед удалением.");
        }
        creatureRepository.delete(creature);
        broadcastAfterCommit();
    }
}
