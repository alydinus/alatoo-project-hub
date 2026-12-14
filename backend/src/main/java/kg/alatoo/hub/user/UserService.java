package kg.alatoo.hub.user;

import kg.alatoo.hub.audit.AuditRecorder;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.Arrays;
import java.util.List;

@Service
public class UserService {

    private static final int PAGE_SIZE = 20;
    private static final List<String> STUDENT_OR_SUPERVISOR = List.of(Role.STUDENT.name(), Role.SUPERVISOR.name());

    private final AppUserRepository users;
    private final CurrentUser currentUser;
    private final AuditRecorder audit;
    private final JdbcClient jdbc;

    public UserService(
            AppUserRepository users,
            CurrentUser currentUser,
            AuditRecorder audit,
            JdbcClient jdbc
    ) {
        this.users = users;
        this.currentUser = currentUser;
        this.audit = audit;
        this.jdbc = jdbc;
    }

    @Transactional(readOnly = true)
    public UserPage list(String q, int page) {
        Viewer actor = administrator();
        if (page < 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Page must not be negative");
        }
        List<String> roles = visibleRoles(actor);
        String term = q == null ? "" : q;
        String match = """
                role IN (:roles)
                AND (position(lower(:q) IN lower(full_name)) > 0 OR position(lower(:q) IN lower(email)) > 0)
                """;
        long total = jdbc.sql("SELECT count(*) FROM app_user WHERE " + match)
                .param("roles", roles)
                .param("q", term)
                .query(Long.class)
                .single();
        List<UserView> items = jdbc.sql("SELECT id, full_name, email, role FROM app_user WHERE " + match
                        + " ORDER BY full_name, id LIMIT :limit OFFSET :offset")
                .param("roles", roles)
                .param("q", term)
                .param("limit", PAGE_SIZE)
                .param("offset", (long) page * PAGE_SIZE)
                .query((rs, row) -> new UserView(
                        rs.getLong("id"),
                        rs.getString("full_name"),
                        rs.getString("email"),
                        Role.valueOf(rs.getString("role"))))
                .list();
        return new UserPage(items, total, page, PAGE_SIZE);
    }

    @Transactional
    public UserView changeRole(long targetId, Role role) {
        long actorId = currentUser.id()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
        if (actorId == targetId) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Nobody changes their own role");
        }
        AppUser actor;
        AppUser target;
        if (actorId < targetId) {
            actor = lockedUser(actorId);
            target = lockedUser(targetId);
        } else {
            target = lockedUser(targetId);
            actor = lockedUser(actorId);
        }
        if (actor.getRole() != Role.ADMIN && actor.getRole() != Role.FACULTY_MODERATOR) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }
        Role previous = target.getRole();
        if (actor.getRole() == Role.FACULTY_MODERATOR
                && !(isStudentOrSupervisor(previous) && isStudentOrSupervisor(role))) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "A faculty moderator switches only students and supervisors");
        }
        if (previous == role) {
            return UserView.from(target);
        }
        target.changeRole(role);
        audit.record(actor.getId(), "ROLE_CHANGED", "USER", targetId, previous.name() + " -> " + role.name());
        return UserView.from(target);
    }

    private AppUser lockedUser(long id) {
        return users.findLockedById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    private Viewer administrator() {
        Viewer viewer = currentUser.viewer();
        if (viewer.role() == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        }
        if (viewer.role() != Role.ADMIN && viewer.role() != Role.FACULTY_MODERATOR) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }
        return viewer;
    }

    private static List<String> visibleRoles(Viewer viewer) {
        if (viewer.role() == Role.ADMIN) {
            return Arrays.stream(Role.values()).map(Role::name).toList();
        }
        return STUDENT_OR_SUPERVISOR;
    }

    private static boolean isStudentOrSupervisor(Role role) {
        return role == Role.STUDENT || role == Role.SUPERVISOR;
    }
}
