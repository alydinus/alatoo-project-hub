package kg.alatoo.hub.project;

import kg.alatoo.hub.audit.AuditRecorder;
import kg.alatoo.hub.user.AppUser;
import kg.alatoo.hub.user.AppUserRepository;
import kg.alatoo.hub.user.CurrentUser;
import kg.alatoo.hub.user.Role;
import kg.alatoo.hub.user.Viewer;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.time.Year;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class ProjectService {

    private static final int FIRST_YEAR = 1990;
    private static final ZoneId UNIVERSITY_ZONE = ZoneId.of("Asia/Bishkek");
    private static final Set<Role> MODERATOR_ROLES = EnumSet.of(
            Role.FACULTY_MODERATOR, Role.INCUBATOR_MANAGER, Role.ADMIN
    );
    private static final Set<ProjectStatus> LEADER_EDITABLE = EnumSet.of(
            ProjectStatus.IDEA, ProjectStatus.RECRUITING, ProjectStatus.IN_PROGRESS
    );

    private final ProjectRepository projectRepository;
    private final TagRepository tagRepository;
    private final AppUserRepository userRepository;
    private final ProjectSearch search;
    private final CurrentUser currentUser;
    private final AuditRecorder audit;
    private final JdbcClient jdbc;

    public ProjectService(
            ProjectRepository projectRepository,
            TagRepository tagRepository,
            AppUserRepository userRepository,
            ProjectSearch search,
            CurrentUser currentUser,
            AuditRecorder audit,
            JdbcClient jdbc
    ) {
        this.projectRepository = projectRepository;
        this.tagRepository = tagRepository;
        this.userRepository = userRepository;
        this.search = search;
        this.currentUser = currentUser;
        this.audit = audit;
        this.jdbc = jdbc;
    }

    @Transactional(readOnly = true)
    public ProjectViews.Catalog catalog(ProjectSearch.Filter filter, int page) {
        if (page < 0) {
            throw badRequest("Page must not be negative");
        }
        ProjectSearch.Result result = search.search(filter, page, currentUser.viewer());
        Map<Long, Project> loaded = projectRepository.findAllById(result.ids()).stream()
                .collect(Collectors.toMap(Project::getId, project -> project));
        List<ProjectViews.Summary> items = result.ids().stream()
                .map(loaded::get)
                .map(this::toSummary)
                .toList();
        return new ProjectViews.Catalog(items, result.total(), page, ProjectSearch.PAGE_SIZE);
    }

    @Transactional(readOnly = true)
    public ProjectViews.Card card(long id) {
        Viewer viewer = currentUser.viewer();
        if (!search.isVisible(id, viewer)) {
            throw notFound();
        }
        return projectRepository.findById(id)
                .map(project -> toCard(project, viewer))
                .orElseThrow(ProjectService::notFound);
    }

    @Transactional
    public ProjectViews.Card create(ProjectRequest body) {
        AppUser actor = currentUser.get().orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
        Viewer viewer = new Viewer(actor.getId(), actor.getRole());
        boolean student = actor.getRole() == Role.STUDENT;
        if (!student && !MODERATOR_ROLES.contains(actor.getRole())) {
            throw forbidden();
        }

        List<ProjectRequest.Member> requestedMembers = orEmpty(body.members());
        List<ProjectMember> members = new ArrayList<>();
        ProjectStatus status;
        ProjectSource source;
        if (student) {
            if (body.status() != null || !requestedMembers.isEmpty()) {
                throw badRequest("Students cannot set a status or members");
            }
            status = ProjectStatus.IDEA;
            source = ProjectSource.SUBMISSION;
            members.add(new ProjectMember(actor.getId(), actor.getFullName(), MemberRole.LEADER));
        } else {
            if (body.status() == null) {
                throw badRequest("Status is required");
            }
            status = body.status();
            if (status == ProjectStatus.IDEA || status == ProjectStatus.MODERATION) {
                throw badRequest("A moderator cannot create a project in status " + status);
            }
            source = ProjectSource.MANUAL;
            if (!ResponsibleModerator.isFor(actor.getRole(), body.type(), status)) {
                throw forbidden();
            }
            requestedMembers.forEach(member -> members.add(new ProjectMember(null, member.fullName(), member.role())));
            requireAtMostOneLeader(members);
        }

        Visibility visibility = visibilityOf(body);
        requireConsent(visibility == Visibility.PUBLIC, body.publicConsent());
        requireCommonFields(body, null);
        requireOpenParent(body.parentProjectId(), viewer);
        resolveSupervisor(body.supervisorId()).ifPresent(supervisor ->
                members.add(new ProjectMember(supervisor.getId(), supervisor.getFullName(), MemberRole.SUPERVISOR)));
        List<Tag> tags = resolveTags(orEmpty(body.tagIds()));

        Instant now = Instant.now();
        Project project = new Project(
                body.type(),
                status,
                body.year(),
                body.unitId(),
                body.programId(),
                visibility,
                body.parentProjectId(),
                source,
                visibility == Visibility.PUBLIC ? now : null,
                actor.getId(),
                now
        );
        replaceContent(project, body, tags);
        members.forEach(project::addMember);

        Project saved = projectRepository.save(project);
        audit.record(actor.getId(), "PROJECT_CREATED", "PROJECT", saved.getId(), null);
        return toCard(saved, viewer);
    }

    @Transactional
    public ProjectViews.Card edit(long id, ProjectRequest body) {
        Viewer viewer = signedIn();
        Project project = visibleProject(id, viewer);
        if (!canEdit(project, viewer)) {
            throw forbidden();
        }
        requireVersion(body.version(), project.getVersion());

        boolean responsible = isResponsible(viewer, project.getType(), project.getStatus());
        if (body.type() != project.getType()) {
            if (project.getStatus() != ProjectStatus.IDEA) {
                throw badRequest("The type can change only in status IDEA");
            }
            if (responsible && !ResponsibleModerator.isFor(viewer.role(), body.type(), project.getStatus())) {
                throw forbidden();
            }
        }
        if (body.members() != null && !responsible) {
            throw badRequest("Only the responsible moderator can replace members");
        }
        Visibility visibility = visibilityOf(body);
        boolean becomingPublic = visibility == Visibility.PUBLIC && project.getVisibility() != Visibility.PUBLIC;
        if (becomingPublic && !canMakePublic(project, viewer)) {
            throw forbidden();
        }
        requireConsent(becomingPublic, body.publicConsent());
        requireCommonFields(body, project.getUnitId());
        List<Tag> tags = resolveTags(orEmpty(body.tagIds()));

        Instant now = Instant.now();
        boolean replaceUnlinked = responsible && body.members() != null;
        List<ProjectMember> members = new ArrayList<>();
        project.getMembers().stream()
                .filter(member -> member.getUserId() != null && member.getRole() != MemberRole.SUPERVISOR)
                .forEach(member -> members.add(new ProjectMember(member.getUserId(), member.getFullName(), member.getRole())));
        if (replaceUnlinked) {
            body.members().forEach(member -> members.add(new ProjectMember(null, member.fullName(), member.role())));
        } else {
            project.getMembers().stream()
                    .filter(member -> member.getUserId() == null)
                    .forEach(member -> members.add(new ProjectMember(null, member.getFullName(), member.getRole())));
        }
        if (body.supervisorId() != null && body.supervisorId().equals(supervisorId(project))) {
            project.getMembers().stream()
                    .filter(member -> member.getRole() == MemberRole.SUPERVISOR
                            && Objects.equals(member.getUserId(), body.supervisorId()))
                    .forEach(member -> members.add(new ProjectMember(member.getUserId(), member.getFullName(), MemberRole.SUPERVISOR)));
        } else {
            resolveSupervisor(body.supervisorId()).ifPresent(supervisor ->
                    members.add(new ProjectMember(supervisor.getId(), supervisor.getFullName(), MemberRole.SUPERVISOR)));
        }
        requireAtMostOneLeader(members);

        project.changeDetails(
                body.type(),
                body.year(),
                body.unitId(),
                body.programId(),
                visibility,
                consentTime(project, visibility, now),
                now
        );
        replaceContent(project, body, tags);
        project.getMembers().clear();
        members.forEach(project::addMember);
        projectRepository.flush();
        audit.record(viewer.userId(), "PROJECT_EDITED", "PROJECT", id, null);
        return toCard(project, viewer);
    }

    @Transactional
    public ProjectViews.Card changeStatus(long id, StatusChangeRequest body) {
        Viewer viewer = signedIn();
        Project project = visibleProject(id, viewer);
        requireVersion(body.version(), project.getVersion());
        Lifecycle.Transition transition = Lifecycle.find(project.getStatus(), body.status())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.CONFLICT, "This status change is not part of the lifecycle"));
        if (!Lifecycle.permits(transition, actorFor(viewer, project))) {
            throw forbidden();
        }
        String comment = blankToNull(body.comment());
        if (transition.commentRequired() && comment == null) {
            throw badRequest("A comment is required for this change");
        }
        project.changeStatus(body.status(), Instant.now());
        projectRepository.flush();
        audit.record(viewer.userId(), "PROJECT_STATUS_" + body.status().name(), "PROJECT", id, comment);
        return toCard(project, viewer);
    }

    private ProjectViews.Summary toSummary(Project project) {
        return new ProjectViews.Summary(
                project.getId(),
                project.getType(),
                project.getStatus(),
                project.getYear(),
                project.getVisibility(),
                project.getUnitId(),
                project.getProgramId(),
                translations(project),
                members(project),
                tags(project)
        );
    }

    private ProjectViews.Card toCard(Project project, Viewer viewer) {
        Long parentId = project.getParentProjectId();
        Long visibleParent = parentId != null && search.isVisible(parentId, viewer) ? parentId : null;
        List<ProjectViews.Attachment> attachments = project.getAttachments().stream()
                .filter(attachment -> viewer.isUniversityUser() || !attachment.isInternal())
                .map(attachment -> new ProjectViews.Attachment(
                        attachment.getKind(), attachment.getUrl(), attachment.isInternal()))
                .toList();
        boolean editable = canEdit(project, viewer);
        boolean membersEditable = editable && isResponsible(viewer, project.getType(), project.getStatus());
        boolean publicAllowed = canMakePublic(project, viewer);
        List<ProjectStatus> allowed = viewer.role() == null
                ? List.of()
                : Lifecycle.targetsFor(project.getStatus(), actorFor(viewer, project));
        String returnComment = project.getStatus() == ProjectStatus.IDEA && editable
                ? latestReturnComment(project.getId())
                : null;
        return new ProjectViews.Card(
                project.getId(),
                project.getType(),
                project.getStatus(),
                project.getYear(),
                project.getVisibility(),
                project.getUnitId(),
                project.getProgramId(),
                unitNames(project.getUnitId()),
                programName(project.getProgramId()),
                translations(project),
                cardMembers(project),
                tags(project),
                project.getSource(),
                attachments,
                project.getCreatedAt(),
                visibleParent,
                supervisorId(project),
                project.getVersion(),
                project.getUpdatedAt(),
                editable,
                membersEditable,
                publicAllowed,
                allowed,
                returnComment
        );
    }

    private boolean canEdit(Project project, Viewer viewer) {
        if (!viewer.isUniversityUser()) {
            return false;
        }
        boolean leaderCanEdit = isLeader(project, viewer) && LEADER_EDITABLE.contains(project.getStatus());
        return leaderCanEdit || isResponsible(viewer, project.getType(), project.getStatus());
    }

    private static boolean canMakePublic(Project project, Viewer viewer) {
        boolean hasLeaderAccount = project.getMembers().stream()
                .anyMatch(member -> member.getRole() == MemberRole.LEADER && member.getUserId() != null);
        return hasLeaderAccount
                ? isLeader(project, viewer)
                : isResponsible(viewer, project.getType(), project.getStatus());
    }

    private static Lifecycle.Actor actorFor(Viewer viewer, Project project) {
        return new Lifecycle.Actor(
                isLeader(project, viewer),
                isResponsible(viewer, project.getType(), project.getStatus()),
                viewer.role()
        );
    }

    private static boolean isLeader(Project project, Viewer viewer) {
        return viewer.isUniversityUser() && project.getMembers().stream()
                .anyMatch(member -> member.getRole() == MemberRole.LEADER
                        && Objects.equals(member.getUserId(), viewer.userId()));
    }

    private static boolean isResponsible(Viewer viewer, ProjectType type, ProjectStatus status) {
        return viewer.role() != null && ResponsibleModerator.isFor(viewer.role(), type, status);
    }

    private static Long supervisorId(Project project) {
        return project.getMembers().stream()
                .filter(member -> member.getRole() == MemberRole.SUPERVISOR && member.getUserId() != null)
                .map(ProjectMember::getUserId)
                .findFirst()
                .orElse(null);
    }

    private String latestReturnComment(long projectId) {
        List<String> comments = jdbc.sql("""
                        SELECT comment FROM audit_log
                        WHERE entity_type = 'PROJECT' AND entity_id = :projectId AND action = 'PROJECT_STATUS_IDEA'
                        ORDER BY id DESC
                        LIMIT 1
                        """)
                .param("projectId", projectId)
                .query(String.class)
                .list();
        return comments.isEmpty() ? null : comments.get(0);
    }

    private Viewer signedIn() {
        Viewer viewer = currentUser.viewer();
        if (viewer.role() == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        }
        return viewer;
    }

    private Project visibleProject(long id, Viewer viewer) {
        if (!search.isVisible(id, viewer)) {
            throw notFound();
        }
        return projectRepository.findById(id).orElseThrow(ProjectService::notFound);
    }

    private static Visibility visibilityOf(ProjectRequest body) {
        return body.visibility() == null ? Visibility.INTERNAL : body.visibility();
    }

    private static void requireVersion(Long requested, Long current) {
        if (requested == null) {
            throw badRequest("Version is required");
        }
        if (!requested.equals(current)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "The project was changed by someone else");
        }
    }

    private static void requireConsent(boolean consentNeeded, Boolean publicConsent) {
        if (consentNeeded && !Boolean.TRUE.equals(publicConsent)) {
            throw badRequest("A public project needs the author's consent");
        }
    }

    private static Instant consentTime(Project project, Visibility visibility, Instant now) {
        if (visibility != Visibility.PUBLIC) {
            return null;
        }
        return project.getVisibility() == Visibility.PUBLIC ? project.getPublicConsentAt() : now;
    }

    private static void requireAtMostOneLeader(List<ProjectMember> members) {
        if (members.stream().filter(member -> member.getRole() == MemberRole.LEADER).count() > 1) {
            throw badRequest("A project has at most one leader");
        }
    }

    private void requireCommonFields(ProjectRequest body, Long storedUnitId) {
        if (body.year() < FIRST_YEAR || body.year() > Year.now(UNIVERSITY_ZONE).getValue() + 1) {
            throw badRequest("Year must be between 1990 and next year");
        }
        if (body.translations() == null || body.translations().isEmpty() || body.translations().containsValue(null)) {
            throw badRequest("At least one translation is required");
        }
        requireUnitAndProgram(body.unitId(), body.programId(), storedUnitId);
    }

    private static void replaceContent(Project project, ProjectRequest body, List<Tag> tags) {
        project.getTranslations().clear();
        body.translations().forEach((lang, translation) ->
                project.addTranslation(lang, new ProjectTranslation(translation.title(), translation.abstractText())));
        project.getAttachments().clear();
        orEmpty(body.attachments()).forEach(attachment -> project.addAttachment(new ProjectAttachment(
                attachment.kind(),
                attachment.url(),
                attachment.kind() == AttachmentKind.THESIS_TEXT || Boolean.TRUE.equals(attachment.internal())
        )));
        project.getTags().clear();
        tags.forEach(project::addTag);
    }

    private static Map<Lang, ProjectViews.Translation> translations(Project project) {
        Map<Lang, ProjectViews.Translation> result = new EnumMap<>(Lang.class);
        project.getTranslations().forEach((lang, translation) ->
                result.put(lang, new ProjectViews.Translation(translation.getTitle(), translation.getAbstractText())));
        return result;
    }

    private static List<ProjectViews.Member> members(Project project) {
        return project.getMembers().stream()
                .map(member -> new ProjectViews.Member(member.getFullName(), member.getRole()))
                .toList();
    }

    private static List<ProjectViews.CardMember> cardMembers(Project project) {
        return project.getMembers().stream()
                .map(member -> new ProjectViews.CardMember(
                        member.getFullName(), member.getRole(), member.getUserId() != null))
                .toList();
    }

    private static List<ProjectViews.Tag> tags(Project project) {
        return project.getTags().stream()
                .sorted(Comparator.comparing(Tag::getId))
                .map(tag -> new ProjectViews.Tag(tag.getId(), tag.getKind(), tag.getName()))
                .toList();
    }

    private Map<Lang, String> unitNames(long unitId) {
        return jdbc.sql("SELECT name_ru, name_ky, name_en FROM unit WHERE id = :unitId")
                .param("unitId", unitId)
                .query((rs, row) -> {
                    Map<Lang, String> names = new EnumMap<>(Lang.class);
                    names.put(Lang.ru, rs.getString("name_ru"));
                    names.put(Lang.ky, rs.getString("name_ky"));
                    names.put(Lang.en, rs.getString("name_en"));
                    return names;
                })
                .single();
    }

    private String programName(Long programId) {
        if (programId == null) {
            return null;
        }
        return jdbc.sql("SELECT name FROM program WHERE id = :programId")
                .param("programId", programId)
                .query(String.class)
                .single();
    }

    private void requireUnitAndProgram(long unitId, Long programId, Long storedUnitId) {
        Optional<Boolean> active = jdbc.sql("SELECT active FROM unit WHERE id = :unitId")
                .param("unitId", unitId)
                .query(Boolean.class)
                .optional();
        if (active.isEmpty()) {
            throw badRequest("Unknown unit");
        }
        if (!active.get() && !Objects.equals(storedUnitId, unitId)) {
            throw badRequest("Unit is not active");
        }
        if (programId != null) {
            boolean programOfUnit = jdbc.sql("SELECT EXISTS (SELECT 1 FROM program WHERE id = :programId AND unit_id = :unitId)")
                    .param("programId", programId)
                    .param("unitId", unitId)
                    .query(Boolean.class)
                    .single();
            if (!programOfUnit) {
                throw badRequest("Program does not belong to the unit");
            }
        }
    }

    private void requireOpenParent(Long parentId, Viewer viewer) {
        if (parentId == null) {
            return;
        }
        boolean open = projectRepository.findById(parentId)
                .map(Project::getStatus)
                .filter(ProjectStatus.OPEN_FOR_CONTINUATION::equals)
                .isPresent();
        if (!open || !search.isVisible(parentId, viewer)) {
            throw badRequest("Parent project must be visible and open for continuation");
        }
    }

    private Optional<AppUser> resolveSupervisor(Long supervisorId) {
        if (supervisorId == null) {
            return Optional.empty();
        }
        AppUser supervisor = userRepository.findById(supervisorId)
                .filter(user -> user.getRole() == Role.SUPERVISOR)
                .orElseThrow(() -> badRequest("Supervisor not found"));
        return Optional.of(supervisor);
    }

    private List<Tag> resolveTags(List<Long> tagIds) {
        Set<Long> distinct = new LinkedHashSet<>(tagIds);
        if (distinct.contains(null)) {
            throw badRequest("Unknown tag");
        }
        List<Tag> found = tagRepository.findAllById(distinct);
        if (found.size() != distinct.size()) {
            throw badRequest("Unknown tag");
        }
        return found;
    }

    private static <T> List<T> orEmpty(List<T> list) {
        return list == null ? List.of() : list;
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value;
    }

    private static ResponseStatusException badRequest(String reason) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, reason);
    }

    private static ResponseStatusException forbidden() {
        return new ResponseStatusException(HttpStatus.FORBIDDEN);
    }

    private static ResponseStatusException notFound() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND);
    }
}
