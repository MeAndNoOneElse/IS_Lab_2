package com.itmo.lab2.service;

import com.itmo.lab2.dto.BookCreatureTypeDto;
import com.itmo.lab2.dto.MagicCityDto;
import com.itmo.lab2.entity.BookCreatureType;
import com.itmo.lab2.entity.MagicCity;
import com.itmo.lab2.exception.EntityNotFoundException;
import com.itmo.lab2.exception.ReferencedEntityException;
import com.itmo.lab2.exception.ValidationException;
import com.itmo.lab2.repository.BookCreatureRepository;
import com.itmo.lab2.repository.MagicCityRepository;
import com.itmo.lab2.websocket.ChangeBroadcaster;
import java.util.Date;
import java.util.List;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * Бизнес-логика магических городов (MagicCity): CRUD, пагинированный список с фильтрами
 * и сортировкой, поиск по ID.
 * <p>
 * {@code @Transactional} на уровне класса — каждый публичный метод выполняется в своей
 * транзакции. Методы только для чтения аннотированы {@code @Transactional(readOnly = true)},
 * чтобы оптимизировать работу с БД (нет накладных расходов на управление транзакцией записи).
 */
@Service
@Transactional
public class MagicCityService {

    private final MagicCityRepository repository;
    private final BookCreatureRepository creatureRepository;
    private final ChangeBroadcaster broadcaster;

    public MagicCityService(MagicCityRepository repository,
                            BookCreatureRepository creatureRepository,
                            ChangeBroadcaster broadcaster) {
        this.repository = repository;
        this.creatureRepository = creatureRepository;
        this.broadcaster = broadcaster;
    }

    /**
     * Возвращает все города в виде списка DTO (используется для выпадающих списков в формах).
     */
    @Transactional(readOnly = true)
    public List<MagicCityDto> findAll() {
        return repository.findAll().stream().map(this::toDto).collect(Collectors.toList());
    }

    /**
     * Возвращает страницу городов с пагинацией, сортировкой и фильтрацией.
     * Параметры: page, size, sortColumn, sortDir, filterColumn, filterValue.
     */
    @Transactional(readOnly = true)
    public List<MagicCityDto> findPaged(int page, int size, String sortColumn, String sortDir,
                                        String filterColumn, String filterValue) {
        return repository.findPaged(page, size, sortColumn, sortDir, filterColumn, filterValue).stream()
                .map(this::toDto).collect(Collectors.toList());
    }

    /**
     * Возвращает общее количество городов, удовлетворяющих фильтрам (для расчёта страниц).
     */
    @Transactional(readOnly = true)
    public long count(String filterColumn, String filterValue) {
        return repository.count(filterColumn, filterValue);
    }

    /**
     * Находит город по ID и возвращает его в виде {@link MagicCityDto}.
     * Бросает {@link EntityNotFoundException}, если город с таким ID не существует.
     */
    @Transactional(readOnly = true)
    public MagicCityDto findById(Long id) {
        MagicCity c = repository.findById(id);
        if (c == null) {
            throw new EntityNotFoundException("Город с id=" + id + " не найден");
        }
        return toDto(c);
    }

    /**
     * Создаёт новый город из {@link MagicCityDto}.
     * Поля: название, площадь, население, дата основания, тип правителя (хоббит/эльф/человек/голлум),
     * флаг столицы, плотность населения.
     * После успешного коммита рассылается WebSocket-уведомление через {@link #broadcastAfterCommit()}.
     * <p>
     * Проверка уникальности названия (программное ограничение, не в БД) и INSERT выполняются
     * в одной транзакции уровня {@code SERIALIZABLE}: при параллельной попытке создать город
     * с тем же названием транзакция-«лузер» при коммите получит ошибку сериализации
     * (SQLState 40001) → 409 Conflict. Никаких JVM-блокировок ({@code synchronized}) не
     * используется — они работают только внутри одного экземпляра приложения.
     */
    @Transactional(isolation = Isolation.SERIALIZABLE)
    public MagicCityDto create(MagicCityDto dto) {
        // Программное ограничение: название города — только буквы, пробелы, дефисы
        if (dto.getName() != null && !dto.getName().matches("^[A-Za-zА-Яа-яЁё\\s\\-]+$")) {
            throw new ValidationException("Название города может содержать только буквы, пробелы и дефисы");
        }
        // Программное ограничение уникальности: название города должно быть уникальным (не в БД).
        if (repository.existsByName(dto.getName())) {
            throw new ValidationException("Город с названием '" + dto.getName() + "' уже существует");
        }
        MagicCity city = new MagicCity();
        city.setName(dto.getName());
        city.setArea(dto.getArea());
        city.setPopulation(dto.getPopulation());
        city.setEstablishmentDate(dto.getEstablishmentDate());
        city.setGovernor(dto.getGovernor() != null
                ? BookCreatureType.valueOf(dto.getGovernor().getCode()) : null);
        city.setCapital(dto.getCapital());
        city.setPopulationDensity(dto.getPopulationDensity());
        repository.save(city);
        broadcastAfterCommit();
        return toDto(city);
    }

    /**
     * Отправляет уведомление WebSocket-клиентам только после коммита транзакции — при
     * SERIALIZABLE-изоляции коммит может откатиться, и уведомлять клиентов не надо.
     * Вне активной транзакции (юнит-тесты) уведомление отправляется напрямую.
     */
    private void broadcastAfterCommit() {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(
                    new TransactionSynchronization() {
                        @Override
                        public void afterCommit() {
                            broadcast();
                        }
                    });
        } else {
            broadcast();
        }
    }

    /**
     * Отправляет всем подключённым WebSocket-клиентам уведомление об изменении городов.
     */
    private void broadcast() {
        broadcaster.broadcastCreatureChanged();
    }

    /**
     * Обновляет город по ID данными из {@link MagicCityDto}.
     * Бросает {@link EntityNotFoundException}, если город не найден.
     * После успешного коммита рассылается WebSocket-уведомление.
     * Выполняется в изоляции {@code SERIALIZABLE} — защита программной уникальности названия.
     */
    @Transactional(isolation = Isolation.SERIALIZABLE)
    public MagicCityDto update(Long id, MagicCityDto dto) {
        MagicCity city = repository.findById(id);
        if (city == null) {
            throw new EntityNotFoundException("Город с id=" + id + " не найден");
        }
        // Программное ограничение: название города — только буквы, пробелы, дефисы
        if (dto.getName() != null && !dto.getName().matches("^[A-Za-zА-Яа-яЁё\\s\\-]+$")) {
            throw new ValidationException("Название города может содержать только буквы, пробелы и дефисы");
        }
        // Программное ограничение уникальности: название должно быть уникальным,
        // но текущее собственное название не считается конфликтом при редактировании.
        if (!city.getName().equals(dto.getName()) && repository.existsByName(dto.getName())) {
            throw new ValidationException("Город с названием '" + dto.getName() + "' уже существует");
        }
        city.setName(dto.getName());
        city.setArea(dto.getArea());
        city.setPopulation(dto.getPopulation());
        city.setEstablishmentDate(dto.getEstablishmentDate());
        city.setGovernor(dto.getGovernor() != null
                ? BookCreatureType.valueOf(dto.getGovernor().getCode()) : null);
        city.setCapital(dto.getCapital());
        city.setPopulationDensity(dto.getPopulationDensity());
        repository.save(city);
        broadcastAfterCommit();
        return toDto(city);
    }

    /**
     * Удаляет город по ID.
     * Сначала проверяет существование (COUNT без загрузки сущности), затем выполняет bulk DELETE.
     * Проверка и удаление выполняются в одной транзакции уровня {@code SERIALIZABLE} —
     * race condition между проверкой и удалением исключён: параллельная транзакция,
     * изменившая/удалившая этот город, приводит транзакцию-«лузер» к ошибке сериализации
     * (SQLState 40001) → 409 Conflict. После успешного коммита рассылается WebSocket-уведомление.
     */
    @Transactional(isolation = Isolation.SERIALIZABLE)
    public void delete(Long id) {
        if (!repository.existsById(id)) {
            throw new EntityNotFoundException("Город с id=" + id + " не найден");
        }
        if (creatureRepository.existsReferencedByCity(id)) {
            throw new ReferencedEntityException(
                    "Невозможно удалить город id=" + id
                            + ": он используется одним или несколькими существами. "
                            + "Отсоедините город от существ перед удалением.");
        }
        repository.deleteById(id);
        broadcastAfterCommit();
    }

    /**
     * Преобразует сущность {@link MagicCity} в DTO {@link MagicCityDto}.
     * Если у города задан тип правителя, преобразует его в {@link BookCreatureTypeDto}.
     */
    private MagicCityDto toDto(MagicCity c) {
        MagicCityDto dto = new MagicCityDto();
        dto.setId(c.getId());
        dto.setName(c.getName());
        dto.setArea(c.getArea());
        dto.setPopulation(c.getPopulation());
        dto.setEstablishmentDate(c.getEstablishmentDate());
        if (c.getGovernor() != null) {
            BookCreatureTypeDto g = new BookCreatureTypeDto(c.getGovernor().name(), c.getGovernor().name());
            dto.setGovernor(g);
        }
        dto.setCapital(c.getCapital());
        dto.setPopulationDensity(c.getPopulationDensity());
        return dto;
    }
}
