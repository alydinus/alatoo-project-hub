package kg.alatoo.hub.audit;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import java.sql.Timestamp;
import java.time.Instant;

@Component
public class AuditRecorder {

    private final JdbcClient jdbc;

    public AuditRecorder(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public void record(long actorId, String action, String entityType, long entityId, String comment) {
        jdbc.sql("""
                        INSERT INTO audit_log (actor_id, action, entity_type, entity_id, comment, created_at)
                        VALUES (:actorId, :action, :entityType, :entityId, :comment, :createdAt)
                        """)
                .param("actorId", actorId)
                .param("action", action)
                .param("entityType", entityType)
                .param("entityId", entityId)
                .param("comment", comment)
                .param("createdAt", Timestamp.from(Instant.now()))
                .update();
    }
}
