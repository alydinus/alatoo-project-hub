package kg.alatoo.hub.project;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class ReferenceService {

    private final JdbcClient jdbc;

    public ReferenceService(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public Reference reference() {
        List<Unit> units = jdbc.sql("SELECT id, type, name_ru, name_ky, name_en FROM unit WHERE active ORDER BY id")
                .query((rs, row) -> new Unit(
                        rs.getLong("id"),
                        rs.getString("type"),
                        rs.getString("name_ru"),
                        rs.getString("name_ky"),
                        rs.getString("name_en")))
                .list();
        List<Program> programs = jdbc.sql("""
                        SELECT p.id, p.unit_id, p.name, p.level
                        FROM program p
                        JOIN unit u ON u.id = p.unit_id
                        WHERE u.active
                        ORDER BY p.id
                        """)
                .query((rs, row) -> new Program(
                        rs.getLong("id"),
                        rs.getLong("unit_id"),
                        rs.getString("name"),
                        rs.getString("level")))
                .list();
        List<ProjectViews.Tag> tags = jdbc.sql("SELECT id, kind, name FROM tag ORDER BY kind, name")
                .query((rs, row) -> new ProjectViews.Tag(
                        rs.getLong("id"),
                        TagKind.valueOf(rs.getString("kind")),
                        rs.getString("name")))
                .list();
        List<Supervisor> supervisors = jdbc.sql("SELECT id, full_name FROM app_user WHERE role = 'SUPERVISOR' ORDER BY full_name, id")
                .query((rs, row) -> new Supervisor(rs.getLong("id"), rs.getString("full_name")))
                .list();
        return new Reference(units, programs, tags, supervisors);
    }

    public record Reference(List<Unit> units, List<Program> programs, List<ProjectViews.Tag> tags, List<Supervisor> supervisors) {
    }

    public record Unit(long id, String type, String nameRu, String nameKy, String nameEn) {
    }

    public record Program(long id, long unitId, String name, String level) {
    }

    public record Supervisor(long id, String name) {
    }
}
