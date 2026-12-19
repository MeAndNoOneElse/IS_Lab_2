package com.itmo.lab2.service;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.itmo.lab2.entity.*;
import com.itmo.lab2.exception.ConflictException;
import com.itmo.lab2.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.SimpleTransactionStatus;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.Date;
import java.util.List;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class ImportServiceTest {
    private ImportService service;
    private BookCreatureRepository creatures;
    private MagicCityRepository cities;
    private RingRepository rings;
    private ImportHistoryRepository history;
    private PlatformTransactionManager transactions;

    @BeforeEach
    void setUp() {
        service = new ImportService();
        creatures = mock(BookCreatureRepository.class);
        cities = mock(MagicCityRepository.class);
        rings = mock(RingRepository.class);
        history = mock(ImportHistoryRepository.class);
        transactions = mock(PlatformTransactionManager.class);
        when(transactions.getTransaction(any())).thenReturn(new SimpleTransactionStatus());
        ReflectionTestUtils.setField(service, "transactionManager", transactions);
        ReflectionTestUtils.setField(service, "objectMapper", new ObjectMapper().findAndRegisterModules()
                .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES));
        ReflectionTestUtils.setField(service, "creatureRepository", creatures);
        ReflectionTestUtils.setField(service, "magicCityRepository", cities);
        ReflectionTestUtils.setField(service, "ringRepository", rings);
        ReflectionTestUtils.setField(service, "historyRepository", history);
        CoordinatesRepository coordinates = mock(CoordinatesRepository.class);
        when(coordinates.save(any())).thenAnswer(i -> i.getArgument(0));
        when(cities.save(any())).thenAnswer(i -> i.getArgument(0));
        when(rings.save(any())).thenAnswer(i -> i.getArgument(0));
        ReflectionTestUtils.setField(service, "coordinatesRepository", coordinates);
    }

    private ImportService.ImportResult run(String extra) {
        return runFile("[{\"name\":\"Creature\",\"age\":10,\"attackLevel\":3,"
                + "\"coordinates\":{\"x\":1,\"y\":2}" + extra + "}]");
    }

    private ImportService.ImportResult runFile(String json) {
        return service.importFromFile(new MockMultipartFile("file", "test.json", "application/json",
                json.getBytes(StandardCharsets.UTF_8)), new User());
    }

    @Test
    void creationDateIsGeneratedByServer() {
        LocalDate beforeImport = LocalDate.now();
        assertThat(run("").isSuccess()).isTrue();
        var captor = org.mockito.ArgumentCaptor.forClass(BookCreature.class);
        verify(creatures).save(captor.capture());
        assertThat(captor.getValue().getCreationDate()).isBetween(beforeImport, LocalDate.now());
    }

    @ParameterizedTest
    @ValueSource(strings = {"\"1900-01-01\"", "null", "0"})
    void rejectsClientSuppliedCreationDate(String value) {
        var result = run(",\"creationDate\":" + value);
        assertThat(result.isSuccess()).isFalse();
        assertThat(result.getMessage()).contains("creationDate", "Unrecognized field");
        verify(creatures, never()).save(any());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "import_correct.json", "import_correct_2.json", "import_correct_3.json",
            "import_correct_with_nulls.json", "import_jmeter.json", "import_update_existing.json"
    })
    void existingValidExampleFilesRemainImportable(String filename) throws Exception {
        // The update example requires the city created by import_correct.json.
        MagicCity city = new MagicCity("Ривенделл", 100f, 1000L, null, BookCreatureType.ELF, false, 10d);
        when(cities.findByName("Ривенделл")).thenReturn(List.of(city));
        assertThat(runFile(Files.readString(Path.of("test_import", filename))).isSuccess()).isTrue();
    }

    @Test
    void createsAndReusesNestedObjectsWithinOneFile() {
        String first = "{\"name\":\"One\",\"age\":1,\"attackLevel\":1,\"coordinates\":{\"x\":1,\"y\":1},"
                + "\"ring\":{\"name\":\"Shared\"},\"creatureLocation\":{\"name\":\"Город\",\"area\":1,"
                + "\"population\":1,\"governor\":\"ELF\",\"capital\":false,\"populationDensity\":1}}";
        String second = "{\"name\":\"Two\",\"age\":1,\"attackLevel\":1,\"coordinates\":{\"x\":2,\"y\":2},"
                + "\"ring\":{\"name\":\"Shared\",\"power\":9},\"creatureLocation\":{\"name\":\"Город\"}}";
        assertThat(runFile("[" + first + "," + second + "]").isSuccess()).isTrue();
        verify(cities, times(1)).findByName("Город");
        verify(rings, times(1)).findByName("Shared");
        var captor = org.mockito.ArgumentCaptor.forClass(BookCreature.class);
        verify(creatures, times(2)).save(captor.capture());
        assertThat(captor.getAllValues().get(0).getRing())
                .isSameAs(captor.getAllValues().get(1).getRing());
        assertThat(captor.getValue().getRing().getPower()).isEqualTo(9L);
        assertThat(captor.getValue().getCreatureLocation().getCapital()).isFalse();
        verify(transactions).getTransaction(argThat(
                d -> d.getIsolationLevel() == TransactionDefinition.ISOLATION_SERIALIZABLE));
        verify(transactions).commit(any());
    }

    @Test
    void partialUpdatePreservesAbsentAndClearsExplicitNull() {
        MagicCity city = new MagicCity("Город", 2f, 4L, new Date(), BookCreatureType.ELF, false, 2d);
        Ring ring = new Ring();
        ring.setName("Ring");
        ring.setPower(7L);
        when(cities.findByName("Город")).thenReturn(List.of(city));
        when(rings.findByName("Ring")).thenReturn(List.of(ring));
        assertThat(run(",\"creatureLocation\":{\"name\":\"Город\",\"population\":8},"
                + "\"ring\":{\"name\":\"Ring\"}").isSuccess()).isTrue();
        assertThat(city.getPopulation()).isEqualTo(8);
        assertThat(city.getArea()).isEqualTo(2f);
        assertThat(city.getEstablishmentDate()).isNotNull();
        assertThat(ring.getPower()).isEqualTo(7);
        assertThat(run(",\"creatureLocation\":{\"name\":\"Город\",\"establishmentDate\":null},"
                + "\"ring\":{\"name\":\"Ring\",\"power\":null}").isSuccess()).isTrue();
        assertThat(city.getEstablishmentDate()).isNull();
        assertThat(ring.getPower()).isNull();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            ",\"ringId\":null", ",\"creatureLocationId\":1",
            ",\"ring\":{\"name\":\"Ring\",\"id\":1}", ",\"creatureLocation\":{\"name\":\"Город\",\"id\":1}",
            ",\"ring\":{\"name\":\"Ring\",\"power\":1.5}",
            ",\"ring\":{\"name\":\"Ring\",\"power\":\"\"}",
            ",\"ring\":{\"name\":\"Ring\",\"power\":\"7\"}",
            ",\"ring\":{\"name\":\"Ring\",\"powerPresent\":true}",
            ",\"creatureLocation\":{\"name\":\"Город\",\"governor\":0}",
            ",\"ring\":{\"name\":\"Ring\",\"power\":5,\"power\":null}",
            ",\"ring\":{\"name\":\"Ring\",\"power\":0}",
            ",\"ring\":{\"name\":\" \"}", ",\"creatureLocation\":{\"name\":\"Город\"}",
            ",\"creatureLocation\":{\"name\":\"Город1\"}", ",\"creatureLocation\":{\"name\":\"Город\",\"governor\":\"ORC\"}"
    })
    void rejectsInvalidNestedFormat(String extra) {
        assertThat(run(extra).isSuccess()).isFalse();
        verify(creatures, never()).save(any());
    }

    @ParameterizedTest
    @ValueSource(strings = {"area", "population", "governor", "capital", "populationDensity"})
    void requiredCityFieldsCannotBeCleared(String field) {
        MagicCity city = new MagicCity("Город", 2f, 4L, null, BookCreatureType.ELF, false, 2d);
        when(cities.findByName("Город")).thenReturn(List.of(city));
        assertThat(run(",\"creatureLocation\":{\"name\":\"Город\",\"" + field + "\":null}").isSuccess()).isFalse();
        verify(transactions).rollback(any());
    }

    @Test
    void rejectsAmbiguousRingWithoutChoosingArbitraryRow() {
        when(rings.findByName("Ring")).thenReturn(List.of(new Ring(), new Ring()));
        assertThat(run(",\"ring\":{\"name\":\"Ring\"}").getMessage()).contains("Неоднозначное");
        verify(rings, never()).save(any());
        verify(transactions).rollback(any());
    }

    @ParameterizedTest
    @ValueSource(strings = {"null", "[]", "[null]", "{}"})
    void rejectsInvalidRoot(String json) {
        assertThat(runFile(json).isSuccess()).isFalse();
        verify(creatures, never()).save(any());
    }

    @Test
    void conflictStillRollsBackAndPropagatesFor409() {
        when(rings.findByName(any())).thenThrow(new ConflictException("parallel"));
        assertThatThrownBy(() -> run(",\"ring\":{\"name\":\"Ring\"}"))
                .isInstanceOf(ConflictException.class);
        verify(transactions).rollback(any());
    }

    @Test
    void duplicateCreatureNamesAreRejectedBeforeWrites() {
        when(creatures.existsByName("Creature")).thenReturn(true);
        assertThat(run("").isSuccess()).isFalse();
        verify(creatures, never()).save(any());
    }

    static Stream<String> invalidRequiredFields() {
        ObjectMapper mapper = new ObjectMapper();
        return Stream.of("name", "age", "attackLevel", "coordinates", "coordinates.x", "coordinates.y")
                .flatMap(field -> Stream.of("absent", "null", "empty").map(mode -> {
                    try {
                        var root = (com.fasterxml.jackson.databind.node.ObjectNode) mapper.readTree(
                                "{\"name\":\"Creature\",\"age\":1,\"attackLevel\":1,\"coordinates\":{\"x\":1,\"y\":2}}");
                        String[] parts = field.split("\\.");
                        var target = parts.length == 1 ? root
                                : (com.fasterxml.jackson.databind.node.ObjectNode) root.get(parts[0]);
                        String key = parts[parts.length - 1];
                        if (mode.equals("absent")) target.remove(key);
                        else if (mode.equals("null")) target.putNull(key);
                        else target.put(key, "");
                        return "[" + root + "]";
                    } catch (Exception e) {
                        throw new IllegalStateException(e);
                    }
                }));
    }

    @ParameterizedTest
    @MethodSource("invalidRequiredFields")
    void requiredCreatureAndCoordinateFieldsRejectAbsentNullEmpty(String json) {
        assertThat(runFile(json).isSuccess()).isFalse();
        verify(creatures, never()).save(any());
    }

    @ParameterizedTest
    @ValueSource(strings = {"", ",\"defenseLevel\":null,\"creatureType\":null,\"ring\":null,\"creatureLocation\":null"})
    void optionalCreatureFieldsAcceptAbsentAndNull(String extra) {
        assertThat(run(extra).isSuccess()).isTrue();
        var captor = org.mockito.ArgumentCaptor.forClass(BookCreature.class);
        verify(creatures).save(captor.capture());
        assertThat(captor.getValue().getDefenseLevel()).isNull();
        assertThat(captor.getValue().getCreatureType()).isNull();
        assertThat(captor.getValue().getRing()).isNull();
        assertThat(captor.getValue().getCreatureLocation()).isNull();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            ",\"defenseLevel\":\"\"", ",\"creatureType\":\"\"", ",\"ring\":\"\"",
            ",\"creatureLocation\":\"\"", ",\"ring\":{}", ",\"creatureLocation\":{}",
            ",\"ring\":{\"name\":null}", ",\"ring\":{\"name\":\"\"}",
            ",\"creatureLocation\":{\"name\":null}", ",\"creatureLocation\":{\"name\":\"\"}",
            ",\"creatureLocation\":{\"name\":\"Город\",\"establishmentDate\":\"\"}",
            ",\"creatureLocation\":{\"name\":\"Город\",\"establishmentDate\":\"2020-02-30\"}",
            ",\"id\":1", ",\"coordinates\":{\"x\":1,\"y\":2,\"id\":1}"
    })
    void rejectsEmptyOptionalValuesAndSystemIds(String extra) {
        assertThat(run(extra).isSuccess()).isFalse();
        verify(creatures, never()).save(any());
    }

    @ParameterizedTest
    @ValueSource(strings = {"area", "population", "governor", "capital", "populationDensity"})
    void newCityRejectsEachMissingRequiredField(String field) throws Exception {
        var city = (com.fasterxml.jackson.databind.node.ObjectNode) new ObjectMapper().readTree(
                "{\"name\":\"Город\",\"area\":1,\"population\":1,\"governor\":\"ELF\","
                        + "\"capital\":false,\"populationDensity\":1}");
        city.remove(field);
        assertThat(run(",\"creatureLocation\":" + city).isSuccess()).isFalse();
        verify(transactions).rollback(any());
    }

    @Test
    void existingNameOnlyCityAndRingPreserveAllFields() {
        MagicCity city = new MagicCity("Город", 2f, 4L, new Date(), BookCreatureType.ELF, false, 2d);
        Ring ring = new Ring();
        ring.setName("Ring");
        ring.setPower(7L);
        when(cities.findByName("Город")).thenReturn(List.of(city));
        when(rings.findByName("Ring")).thenReturn(List.of(ring));
        assertThat(run(",\"creatureLocation\":{\"name\":\"Город\"},\"ring\":{\"name\":\"Ring\"}").isSuccess()).isTrue();
        assertThat(city.getArea()).isEqualTo(2f);
        assertThat(city.getPopulation()).isEqualTo(4);
        assertThat(city.getGovernor()).isEqualTo(BookCreatureType.ELF);
        assertThat(city.getCapital()).isFalse();
        assertThat(city.getPopulationDensity()).isEqualTo(2d);
        assertThat(city.getEstablishmentDate()).isNotNull();
        assertThat(ring.getPower()).isEqualTo(7);
    }
}
