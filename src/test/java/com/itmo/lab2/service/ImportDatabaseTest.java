package com.itmo.lab2.service;

import com.itmo.lab2.entity.User;
import com.itmo.lab2.repository.UserRepository;
import com.itmo.lab2.config.ImportLockFilter;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import javax.sql.DataSource;
import java.nio.charset.StandardCharsets;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** Opt-in: IMPORT_DB_TESTS=true ./gradlew test --tests '*ImportDatabaseTest' --rerun-tasks.
 * Uses the configured PostgreSQL, only creates/deletes its own uniquely named test records.
 */
@SpringBootTest
@EnabledIfEnvironmentVariable(named = "IMPORT_DB_TESTS", matches = "true")
class ImportDatabaseTest {
    @Autowired private ImportService service;
    @Autowired private UserRepository users;
    @Autowired private DataSource dataSource;
    @Autowired private ImportLockFilter importLockFilter;

    @Test
    void concurrentImportLockRejectsRequestWith409() throws Exception {
        try (var connection = dataSource.getConnection()) {
            connection.setAutoCommit(false);
            try (var statement = connection.createStatement()) {
                statement.execute("SELECT pg_advisory_xact_lock(hashtext('lab2_import_http'))");
            }
            try {
                var request = new MockHttpServletRequest("POST", "/import");
                var response = new MockHttpServletResponse();
                importLockFilter.doFilter(request, response, (req, res) -> {
                    throw new AssertionError("Concurrent request must not reach the import service");
                });
                assertThat(response.getStatus()).isEqualTo(409);
                assertThat(response.getContentAsString()).contains("другой импорт уже выполняется");
            } finally {
                connection.rollback();
            }
        }
    }

    @Test
    void commitsNestedReuseAndRollsBackNewObjectsAndExistingUpdates() {
        JdbcTemplate jdbc = new JdbcTemplate(dataSource);
        String tag = "ImportRegression" + UUID.randomUUID().toString().replaceAll("[^a-f]", "");
        String city = tag + " City";
        String ring = tag + " Ring";
        User user = users.findByUsername("admin").orElseThrow();
        try {
            assertThat(upload(user, tag + "-initial", "[" + creature(tag + "One",
                    "{\"name\":\"" + city + "\",\"area\":2,\"population\":4,\"governor\":\"ELF\","
                            + "\"capital\":false,\"populationDensity\":2,\"establishmentDate\":\"2000-01-02\"}",
                    "{\"name\":\"" + ring + "\",\"power\":7}") + ","
                    + creature(tag + "Two", "{\"name\":\"" + city + "\"}", "{\"name\":\"" + ring + "\"}") + "]")
                    .isSuccess()).isTrue();
            assertThat(count(jdbc, "magic_city", city)).isEqualTo(1);
            assertThat(count(jdbc, "ring", ring)).isEqualTo(1);
            assertThat(jdbc.queryForObject("SELECT count(DISTINCT creature_location_id) FROM s465029.book_creature "
                    + "WHERE name LIKE ?", Integer.class, tag + "%")).isEqualTo(1);

            // First row modifies existing records, second creates new ones; third fails after both.
            String broken = "[" + creature(tag + "Three", "{\"name\":\"" + city + "\",\"population\":99,"
                    + "\"establishmentDate\":null}", "{\"name\":\"" + ring + "\",\"power\":null}") + ","
                    + creature(tag + "Four", "{\"name\":\"" + city + " New\",\"area\":1,\"population\":1,"
                    + "\"governor\":\"HUMAN\",\"capital\":true,\"populationDensity\":1}",
                    "{\"name\":\"" + ring + " New\"}") + ","
                    + creature(tag + "Five", "{\"name\":\"" + city + " Missing\"}", "null") + "]";
            assertThat(upload(user, tag + "-rollback", broken).isSuccess()).isFalse();
            assertThat(jdbc.queryForObject("SELECT population FROM s465029.magic_city WHERE name=?", Long.class, city))
                    .isEqualTo(4);
            assertThat(jdbc.queryForObject("SELECT establishment_date IS NOT NULL FROM s465029.magic_city WHERE name=?",
                    Boolean.class, city)).isTrue();
            assertThat(jdbc.queryForObject("SELECT power FROM s465029.ring WHERE name=?", Long.class, ring)).isEqualTo(7);
            assertThat(count(jdbc, "magic_city", city + " New")).isZero();
            assertThat(count(jdbc, "ring", ring + " New")).isZero();
            assertThat(count(jdbc, "book_creature", tag + "Three")).isZero();
            assertThat(jdbc.queryForObject("SELECT status FROM s465029.import_history WHERE filename=?",
                    String.class, tag + "-rollback.json")).isEqualTo("FAILED");

            assertThat(upload(user, tag + "-clear", "[" + creature(tag + "Six",
                    "{\"name\":\"" + city + "\",\"establishmentDate\":null}",
                    "{\"name\":\"" + ring + "\",\"power\":null}") + "]").isSuccess()).isTrue();
            assertThat(jdbc.queryForObject("SELECT power IS NULL FROM s465029.ring WHERE name=?",
                    Boolean.class, ring)).isTrue();
            assertThat(jdbc.queryForObject("SELECT establishment_date IS NULL FROM s465029.magic_city WHERE name=?",
                    Boolean.class, city)).isTrue();
        } finally {
            // Remove only records owned by this run, including their coordinates and import history.
            var coordinateIds = jdbc.queryForList("SELECT coordinates_id FROM s465029.book_creature WHERE name LIKE ?",
                    Long.class, tag + "%");
            jdbc.update("DELETE FROM s465029.book_creature WHERE name LIKE ?", tag + "%");
            coordinateIds.forEach(id -> jdbc.update("DELETE FROM s465029.coordinates WHERE id=?", id));
            jdbc.update("DELETE FROM s465029.magic_city WHERE name LIKE ?", tag + "%");
            jdbc.update("DELETE FROM s465029.ring WHERE name LIKE ?", tag + "%");
            jdbc.update("DELETE FROM s465029.import_history WHERE filename LIKE ?", tag + "%");
        }
    }

    private long count(JdbcTemplate jdbc, String table, String name) {
        return jdbc.queryForObject("SELECT count(*) FROM s465029." + table + " WHERE name=?", Long.class, name);
    }

    private String creature(String name, String city, String ring) {
        return "{\"name\":\"" + name + "\",\"age\":1,\"attackLevel\":1,\"coordinates\":{\"x\":1,\"y\":2},"
                + "\"creatureLocation\":" + city + ",\"ring\":" + ring + "}";
    }

    private ImportService.ImportResult upload(User user, String filename, String json) {
        return service.importFromFile(new MockMultipartFile("file", filename + ".json", "application/json",
                json.getBytes(StandardCharsets.UTF_8)), user);
    }
}
