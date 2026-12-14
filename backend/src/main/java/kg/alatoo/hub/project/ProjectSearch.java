package kg.alatoo.hub.project;

import kg.alatoo.hub.user.Viewer;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

@Component
public class ProjectSearch {

    public static final int PAGE_SIZE = 20;

    private static final String VISIBLE = """
            (
                (p.status NOT IN ('IDEA', 'MODERATION')
                    AND (p.visibility = 'PUBLIC'
                        OR (p.visibility = 'INTERNAL' AND :role NOT IN ('GUEST', 'PARTNER'))))
                OR EXISTS (SELECT 1 FROM project_member m WHERE m.project_id = p.id AND m.user_id = :userId)
                OR :role = 'ADMIN'
                OR (:role = 'INCUBATOR_MANAGER' AND (p.type IN ('STARTUP', 'PARTNER_TASK') OR p.status = 'STARTUP'))
                OR (:role = 'FACULTY_MODERATOR' AND p.type NOT IN ('STARTUP', 'PARTNER_TASK') AND p.status <> 'STARTUP')
            )
            """;

    private static final String MATCH = """
            (t.lang = 'ru' AND t.search @@ websearch_to_tsquery('russian', :q))
            OR (t.lang = 'en' AND t.search @@ websearch_to_tsquery('english', :q))
            OR (t.lang = 'ky' AND t.search @@ websearch_to_tsquery('simple', :q))
            """;

    private static final String RANK = """
            CASE t.lang
                WHEN 'ru' THEN websearch_to_tsquery('russian', :q)
                WHEN 'en' THEN websearch_to_tsquery('english', :q)
                ELSE websearch_to_tsquery('simple', :q)
            END
            """;

    private final JdbcClient jdbc;

    public ProjectSearch(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public record Filter(
            String q,
            ProjectType type,
            Integer year,
            Long programId,
            ProjectStatus status,
            Long tagId,
            String supervisor,
            boolean mine
    ) {
    }

    public record Result(List<Long> ids, long total) {
    }

    public boolean isVisible(long projectId, Viewer viewer) {
        return jdbc.sql("SELECT EXISTS (SELECT 1 FROM project p WHERE p.id = :projectId AND " + VISIBLE + ")")
                .paramSource(visibilityParams(viewer).addValue("projectId", projectId))
                .query(Boolean.class)
                .single();
    }

    public Result search(Filter filter, int page, Viewer viewer) {
        String q = blankToNull(filter.q());
        String supervisor = blankToNull(filter.supervisor());
        MapSqlParameterSource params = visibilityParams(viewer);
        List<String> conditions = new ArrayList<>();
        conditions.add(VISIBLE);
        if (q != null) {
            conditions.add("EXISTS (SELECT 1 FROM project_translation t WHERE t.project_id = p.id AND (" + MATCH + "))");
            params.addValue("q", q);
        }
        if (filter.type() != null) {
            conditions.add("p.type = :type");
            params.addValue("type", filter.type().name());
        }
        if (filter.year() != null) {
            conditions.add("p.year = :year");
            params.addValue("year", filter.year());
        }
        if (filter.programId() != null) {
            conditions.add("p.program_id = :programId");
            params.addValue("programId", filter.programId());
        }
        if (filter.status() != null) {
            conditions.add("p.status = :status");
            params.addValue("status", filter.status().name());
        }
        if (filter.tagId() != null) {
            conditions.add("EXISTS (SELECT 1 FROM project_tag pt WHERE pt.project_id = p.id AND pt.tag_id = :tagId)");
            params.addValue("tagId", filter.tagId());
        }
        if (filter.mine()) {
            conditions.add("EXISTS (SELECT 1 FROM project_member m WHERE m.project_id = p.id AND m.user_id = :userId)");
        }
        if (supervisor != null) {
            conditions.add("EXISTS (SELECT 1 FROM project_member m WHERE m.project_id = p.id"
                    + " AND m.role = 'SUPERVISOR' AND position(lower(:supervisor) IN lower(m.full_name)) > 0)");
            params.addValue("supervisor", supervisor);
        }
        String where = String.join(" AND ", conditions);
        String order = q == null
                ? "p.created_at DESC, p.id DESC"
                : "(SELECT max(ts_rank(t.search, " + RANK + ")) FROM project_translation t"
                + " WHERE t.project_id = p.id AND (" + MATCH + ")) DESC, p.created_at DESC, p.id DESC";

        long total = jdbc.sql("SELECT count(*) FROM project p WHERE " + where)
                .paramSource(params)
                .query(Long.class)
                .single();
        params.addValue("limit", PAGE_SIZE).addValue("offset", (long) page * PAGE_SIZE);
        List<Long> ids = jdbc.sql("SELECT p.id FROM project p WHERE " + where
                        + " ORDER BY " + order + " LIMIT :limit OFFSET :offset")
                .paramSource(params)
                .query(Long.class)
                .list();
        return new Result(ids, total);
    }

    private static MapSqlParameterSource visibilityParams(Viewer viewer) {
        return new MapSqlParameterSource()
                .addValue("role", viewer.roleName())
                .addValue("userId", viewer.userId());
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value;
    }
}
