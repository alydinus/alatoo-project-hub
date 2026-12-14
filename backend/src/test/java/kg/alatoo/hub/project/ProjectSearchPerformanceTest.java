package kg.alatoo.hub.project;

import com.jayway.jsonpath.JsonPath;
import kg.alatoo.hub.PostgresTestConfig;
import kg.alatoo.hub.project.ProjectFixtures.TestUser;
import kg.alatoo.hub.user.Role;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Import(PostgresTestConfig.class)
class ProjectSearchPerformanceTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ProjectFixtures fixtures;

    @Autowired
    private JdbcClient jdbc;

    private Long owner;

    @Test
    void nfr1_searchOver5000ProjectsAnswersWithinOneSecond() throws Exception {
        TestUser admin = fixtures.user(Role.ADMIN);
        owner = admin.id();
        jdbc.sql("""
                        WITH inserted AS (
                            INSERT INTO project (type, status, year, unit_id, visibility, source, created_by, created_at, updated_at)
                            SELECT 'THESIS', 'RECRUITING', 2026, (SELECT id FROM unit WHERE type = 'FACULTY'),
                                   'PUBLIC', 'SUBMISSION', :owner, now(), now()
                            FROM generate_series(1, 5000)
                            RETURNING id
                        )
                        INSERT INTO project_translation (project_id, lang, title, abstract)
                        SELECT id, 'en', 'Bulk load project ' || id,
                               'Generated abstract for the search load test about sensors and networks'
                        FROM inserted
                        """)
                .param("owner", owner)
                .update();
        jdbc.sql("ANALYZE project").update();
        jdbc.sql("ANALYZE project_translation").update();

        long started = System.nanoTime();
        String body = mvc.perform(get("/api/projects").param("q", "sensors"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        Duration elapsed = Duration.ofNanos(System.nanoTime() - started);

        assertThat(JsonPath.<Number>read(body, "$.total").longValue()).isGreaterThanOrEqualTo(5000);
        assertThat(elapsed).as("search over 5000 projects").isLessThan(Duration.ofSeconds(1));
        System.out.println("NFR-1 search over 5000 projects took " + elapsed.toMillis() + " ms");
    }

    @AfterEach
    void removeBulkRows() {
        if (owner == null) {
            return;
        }
        jdbc.sql("DELETE FROM project_translation WHERE project_id IN (SELECT id FROM project WHERE created_by = :owner)")
                .param("owner", owner)
                .update();
        jdbc.sql("DELETE FROM project WHERE created_by = :owner").param("owner", owner).update();
        owner = null;
    }
}
