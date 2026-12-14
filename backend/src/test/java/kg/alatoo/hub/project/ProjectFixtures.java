package kg.alatoo.hub.project;

import kg.alatoo.hub.user.Role;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.UUID;

@Component
public class ProjectFixtures {

    public record TestUser(long id, String email, Role role) {
    }

    public record Spec(
            long createdBy,
            ProjectType type,
            ProjectStatus status,
            Visibility visibility,
            int year,
            Long programId,
            Instant createdAt
    ) {
    }

    private final JdbcClient jdbc;

    public ProjectFixtures(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public TestUser user(Role role) {
        String email = "fx-" + UUID.randomUUID() + "@alatoo.edu.kg";
        long id = jdbc.sql("INSERT INTO app_user (email, full_name, role, created_at) "
                        + "VALUES (:email, :name, :role, now()) RETURNING id")
                .param("email", email)
                .param("name", "Fixture " + role.name().toLowerCase())
                .param("role", role.name())
                .query(Long.class)
                .single();
        return new TestUser(id, email, role);
    }

    public long facultyUnit() {
        return jdbc.sql("SELECT id FROM unit WHERE type = 'FACULTY'").query(Long.class).single();
    }

    public long centerUnit() {
        return jdbc.sql("SELECT id FROM unit WHERE type = 'CENTER'").query(Long.class).single();
    }

    public long program(long unitId) {
        return jdbc.sql("INSERT INTO program (unit_id, name, level) VALUES (:unitId, :name, 'BACHELOR') RETURNING id")
                .param("unitId", unitId)
                .param("name", "Program " + UUID.randomUUID())
                .query(Long.class)
                .single();
    }

    public long tag(TagKind kind) {
        return jdbc.sql("INSERT INTO tag (kind, name) VALUES (:kind, :name) RETURNING id")
                .param("kind", kind.name())
                .param("name", "Tag " + UUID.randomUUID())
                .query(Long.class)
                .single();
    }

    public long project(TestUser createdBy, ProjectType type, ProjectStatus status, Visibility visibility) {
        return insert(new Spec(createdBy.id(), type, status, visibility, 2026, null, Instant.now()));
    }

    public long insert(Spec spec) {
        return jdbc.sql("""
                        INSERT INTO project (type, status, year, unit_id, program_id, visibility, source,
                                             public_consent_at, created_by, created_at, updated_at)
                        VALUES (:type, :status, :year, :unitId, :programId, :visibility, 'MANUAL',
                                CASE WHEN :visibility = 'PUBLIC' THEN now() END,
                                :createdBy, :createdAt, :createdAt)
                        RETURNING id
                        """)
                .param("type", spec.type().name())
                .param("status", spec.status().name())
                .param("year", spec.year())
                .param("unitId", facultyUnit())
                .param("programId", spec.programId())
                .param("visibility", spec.visibility().name())
                .param("createdBy", spec.createdBy())
                .param("createdAt", Timestamp.from(spec.createdAt()))
                .query(Long.class)
                .single();
    }

    public void translation(long projectId, String lang, String title, String abstractText) {
        jdbc.sql("INSERT INTO project_translation (project_id, lang, title, abstract) "
                        + "VALUES (:projectId, :lang, :title, :abstract)")
                .param("projectId", projectId)
                .param("lang", lang)
                .param("title", title)
                .param("abstract", abstractText)
                .update();
    }

    public void member(long projectId, Long userId, String fullName, MemberRole role) {
        jdbc.sql("INSERT INTO project_member (project_id, user_id, full_name, role) "
                        + "VALUES (:projectId, :userId, :fullName, :role)")
                .param("projectId", projectId)
                .param("userId", userId)
                .param("fullName", fullName)
                .param("role", role.name())
                .update();
    }

    public void tagged(long projectId, long tagId) {
        jdbc.sql("INSERT INTO project_tag (project_id, tag_id) VALUES (:projectId, :tagId)")
                .param("projectId", projectId)
                .param("tagId", tagId)
                .update();
    }

    public void attachment(long projectId, AttachmentKind kind, String url, boolean internal) {
        jdbc.sql("INSERT INTO attachment (project_id, kind, url, internal) VALUES (:projectId, :kind, :url, :internal)")
                .param("projectId", projectId)
                .param("kind", kind.name())
                .param("url", url)
                .param("internal", internal)
                .update();
    }
}
