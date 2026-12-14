package kg.alatoo.hub;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@Import(PostgresTestConfig.class)
class SearchIndexTest {

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void fr18_russianAbstractIsFoundByAnotherGrammaticalForm() {
        Long authorId = jdbc.queryForObject(
                "INSERT INTO app_user (email, full_name, role, created_at) "
                        + "VALUES ('search-author@alatoo.edu.kg', 'Автор поиска', 'STUDENT', now()) RETURNING id",
                Long.class);
        Long unitId = jdbc.queryForObject("SELECT id FROM unit WHERE type = 'FACULTY'", Long.class);
        Long projectId = jdbc.queryForObject(
                "INSERT INTO project (type, status, year, unit_id, visibility, source, created_by, created_at, updated_at) "
                        + "VALUES ('THESIS', 'IDEA', 2026, ?, 'PUBLIC', 'SUBMISSION', ?, now(), now()) RETURNING id",
                Long.class, unitId, authorId);
        jdbc.update(
                "INSERT INTO project_translation (project_id, lang, title, abstract) VALUES (?, 'ru', ?, ?)",
                projectId,
                "Система для анализа документов",
                "Работа посвящена распознавание изображений в медицинских снимках");

        Integer matches = jdbc.queryForObject(
                "SELECT count(*) FROM project_translation WHERE project_id = ? AND search @@ plainto_tsquery('russian', ?)",
                Integer.class, projectId, "изображения");

        assertThat(matches).isEqualTo(1);
    }
}
