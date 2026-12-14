package kg.alatoo.hub.project;

import com.jayway.jsonpath.JsonPath;
import kg.alatoo.hub.PostgresTestConfig;
import kg.alatoo.hub.project.ProjectFixtures.TestUser;
import kg.alatoo.hub.user.Role;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Import(PostgresTestConfig.class)
class ProjectLifecycleTest {

    private enum Actor {LEADER, OTHER_STUDENT, FACULTY_MODERATOR, INCUBATOR_MANAGER, ADMIN}

    private enum Who {LEADER, LEADER_OR_RESPONSIBLE, RESPONSIBLE, MANAGER_OR_ADMIN}

    private record Row(ProjectStatus from, ProjectStatus to, Who who, boolean commentRequired) {
    }

    private record Cast(TestUser leader, TestUser other, TestUser faculty, TestUser manager, TestUser admin) {

        TestUser account(Actor actor) {
            return switch (actor) {
                case LEADER -> leader;
                case OTHER_STUDENT -> other;
                case FACULTY_MODERATOR -> faculty;
                case INCUBATOR_MANAGER -> manager;
                case ADMIN -> admin;
            };
        }
    }

    private static final List<Row> SPEC = List.of(
            new Row(ProjectStatus.IDEA, ProjectStatus.MODERATION, Who.LEADER, false),
            new Row(ProjectStatus.MODERATION, ProjectStatus.RECRUITING, Who.RESPONSIBLE, false),
            new Row(ProjectStatus.MODERATION, ProjectStatus.IDEA, Who.RESPONSIBLE, true),
            new Row(ProjectStatus.RECRUITING, ProjectStatus.IN_PROGRESS, Who.LEADER_OR_RESPONSIBLE, false),
            new Row(ProjectStatus.IN_PROGRESS, ProjectStatus.DEFENDED, Who.RESPONSIBLE, false),
            new Row(ProjectStatus.DEFENDED, ProjectStatus.OPEN_FOR_CONTINUATION, Who.RESPONSIBLE, false),
            new Row(ProjectStatus.DEFENDED, ProjectStatus.ARCHIVED, Who.RESPONSIBLE, false),
            new Row(ProjectStatus.DEFENDED, ProjectStatus.STARTUP, Who.MANAGER_OR_ADMIN, false)
    );

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ProjectFixtures fixtures;

    @Autowired
    private JdbcClient jdbc;

    @Test
    void fr16_onlyTableTransitionsAreAcceptedAndOnlyForTheirActors() throws Exception {
        Cast cast = cast();
        for (ProjectType type : List.of(ProjectType.THESIS, ProjectType.STARTUP)) {
            for (ProjectStatus from : ProjectStatus.values()) {
                for (Actor actor : Actor.values()) {
                    String where = type + " " + from + " " + actor;
                    Set<ProjectStatus> offered = offeredTransitions(cast, type, from, actor);
                    Set<ProjectStatus> accepted = EnumSet.noneOf(ProjectStatus.class);
                    for (ProjectStatus to : ProjectStatus.values()) {
                        long id = project(cast, type, from);
                        int code = postStatus(cast.account(actor), id, to, "Reason")
                                .andReturn().getResponse().getStatus();

                        assertThat(code).as("%s -> %s", where, to).isEqualTo(expectedCode(actor, type, from, to));
                        if (code == 200) {
                            accepted.add(to);
                            assertThat(statusOf(id)).as("%s -> %s", where, to).isEqualTo(to);
                        }
                    }
                    assertThat(offered).as("allowedTransitions for %s", where).isEqualTo(accepted);
                }
            }
        }
    }

    @Test
    void fr16_guestCannotChangeStatusAndSeesNoTransitions() throws Exception {
        Cast cast = cast();
        long id = project(cast, ProjectType.THESIS, ProjectStatus.IDEA);

        postStatus(null, id, ProjectStatus.MODERATION, null).andExpect(status().isUnauthorized());

        long published = fixtures.project(cast.leader(), ProjectType.THESIS, ProjectStatus.RECRUITING, Visibility.PUBLIC);
        fixtures.member(published, cast.leader().id(), "Leader", MemberRole.LEADER);
        mvc.perform(get("/api/projects/{id}", published))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.allowedTransitions.length()").value(0))
                .andExpect(jsonPath("$.canEdit").value(false));
    }

    @Test
    void fr16_partnerLeaderCanNeitherEditNorChangeStatus() throws Exception {
        TestUser partner = fixtures.user(Role.PARTNER);
        long idea = fixtures.project(partner, ProjectType.THESIS, ProjectStatus.IDEA, Visibility.PUBLIC);
        long recruiting = fixtures.project(partner, ProjectType.THESIS, ProjectStatus.RECRUITING, Visibility.PUBLIC);
        for (long id : List.of(idea, recruiting)) {
            fixtures.member(id, partner.id(), "Partner", MemberRole.LEADER);
            fixtures.translation(id, "ru", "Title", "Abstract");
        }

        mvc.perform(get("/api/projects/{id}", idea).with(as(partner)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.canEdit").value(false))
                .andExpect(jsonPath("$.allowedTransitions.length()").value(0));
        mvc.perform(get("/api/projects/{id}", recruiting).with(as(partner)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.allowedTransitions.length()").value(0));

        postStatus(partner, idea, ProjectStatus.MODERATION, null).andExpect(status().isForbidden());
        postStatus(partner, recruiting, ProjectStatus.IN_PROGRESS, null).andExpect(status().isForbidden());
        assertThat(statusOf(idea)).isEqualTo(ProjectStatus.IDEA);
        assertThat(statusOf(recruiting)).isEqualTo(ProjectStatus.RECRUITING);
    }

    @Test
    void fr16_commentIsRequiredAndLimitedWhereTheTableSaysSo() throws Exception {
        Cast cast = cast();
        long blank = project(cast, ProjectType.THESIS, ProjectStatus.MODERATION);
        long longComment = project(cast, ProjectType.THESIS, ProjectStatus.MODERATION);
        long exact = project(cast, ProjectType.THESIS, ProjectStatus.MODERATION);
        long optional = project(cast, ProjectType.THESIS, ProjectStatus.IDEA);

        postStatus(cast.faculty(), blank, ProjectStatus.IDEA, "   ").andExpect(status().isBadRequest());
        postStatus(cast.faculty(), blank, ProjectStatus.IDEA, null).andExpect(status().isBadRequest());
        postStatus(cast.faculty(), longComment, ProjectStatus.IDEA, "c".repeat(1001))
                .andExpect(status().isBadRequest());
        postStatus(cast.faculty(), exact, ProjectStatus.IDEA, "c".repeat(1000)).andExpect(status().isOk());
        postStatus(cast.leader(), optional, ProjectStatus.MODERATION, null).andExpect(status().isOk());
        assertThat(statusOf(blank)).isEqualTo(ProjectStatus.MODERATION);
    }

    @Test
    void fr16_simultaneousChangesOnlyOneSucceeds() throws Exception {
        Cast cast = cast();
        long id = project(cast, ProjectType.THESIS, ProjectStatus.IDEA);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            List<Future<Integer>> results = new ArrayList<>();
            for (int i = 0; i < 2; i++) {
                results.add(pool.submit(() -> postStatus(cast.leader(), id, ProjectStatus.MODERATION, null)
                        .andReturn().getResponse().getStatus()));
            }
            List<Integer> codes = new ArrayList<>();
            for (Future<Integer> result : results) {
                codes.add(result.get());
            }
            assertThat(codes).containsExactlyInAnyOrder(200, 409);
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void fr16_statusChangeNeedsTheVersionTheModeratorSaw() throws Exception {
        Cast cast = cast();
        long id = project(cast, ProjectType.THESIS, ProjectStatus.MODERATION);

        postStatusWithVersion(cast.faculty(), id, ProjectStatus.IDEA, "Clarify", null)
                .andExpect(status().isBadRequest());
        assertThat(statusOf(id)).isEqualTo(ProjectStatus.MODERATION);
    }

    @Test
    void fr16_oldVersionIsRefusedAfterReturnEditAndResubmission() throws Exception {
        Cast cast = cast();
        long id = project(cast, ProjectType.THESIS, ProjectStatus.MODERATION);
        long seen = version(id);

        postStatusWithVersion(cast.faculty(), id, ProjectStatus.IDEA, "Clarify the goal", seen)
                .andExpect(status().isOk());
        edit(cast.leader(), id, ProjectJson.request(ProjectType.THESIS, fixtures.facultyUnit(),
                        ProjectJson.ru("Clarified"), ", \"version\": " + version(id)))
                .andExpect(status().isOk());
        postStatus(cast.leader(), id, ProjectStatus.MODERATION, null).andExpect(status().isOk());

        postStatusWithVersion(cast.faculty(), id, ProjectStatus.RECRUITING, null, seen)
                .andExpect(status().isConflict());
        assertThat(statusOf(id)).isEqualTo(ProjectStatus.MODERATION);
        assertThat(logCount(id)).isEqualTo(2);

        postStatus(cast.faculty(), id, ProjectStatus.RECRUITING, null).andExpect(status().isOk());
        assertThat(statusOf(id)).isEqualTo(ProjectStatus.RECRUITING);
    }

    @Test
    void fr17_successfulChangeWritesOneLogEntryWithComment() throws Exception {
        Cast cast = cast();
        long id = project(cast, ProjectType.THESIS, ProjectStatus.IDEA);

        postStatus(cast.leader(), id, ProjectStatus.MODERATION, "Ready for review").andExpect(status().isOk());

        assertThat(jdbc.sql("SELECT comment FROM audit_log WHERE entity_type = 'PROJECT' AND entity_id = :id "
                        + "AND action = 'PROJECT_STATUS_MODERATION' AND actor_id = :actor")
                .param("id", id)
                .param("actor", cast.leader().id())
                .query(String.class)
                .list()).containsExactly("Ready for review");
        assertThat(logCount(id)).isEqualTo(1);
    }

    @Test
    void fr17_rejectedChangesWriteNoLogEntry() throws Exception {
        Cast cast = cast();
        long id = project(cast, ProjectType.THESIS, ProjectStatus.MODERATION);

        postStatus(cast.other(), id, ProjectStatus.IDEA, "x").andExpect(status().isNotFound());
        postStatus(cast.leader(), id, ProjectStatus.ARCHIVED, "x").andExpect(status().isConflict());
        postStatus(cast.faculty(), id, ProjectStatus.IDEA, " ").andExpect(status().isBadRequest());
        postStatus(cast.manager(), id, ProjectStatus.RECRUITING, "x").andExpect(status().isNotFound());

        assertThat(logCount(id)).isZero();
    }

    @Test
    void fr22_moderationQueueShowsFacultyThesesAndManagerStartups() throws Exception {
        Cast cast = cast();
        long tag = fixtures.tag(TagKind.DOMAIN);
        long thesis = project(cast, ProjectType.THESIS, ProjectStatus.MODERATION);
        long startup = project(cast, ProjectType.STARTUP, ProjectStatus.MODERATION);
        fixtures.tagged(thesis, tag);
        fixtures.tagged(startup, tag);

        assertThat(queue(cast.faculty(), tag)).containsExactly(thesis);
        assertThat(queue(cast.manager(), tag)).containsExactly(startup);
    }

    @Test
    void fr23_leaderSeesReturnCommentUntilResubmission() throws Exception {
        Cast cast = cast();
        TestUser member = fixtures.user(Role.STUDENT);
        long id = project(cast, ProjectType.THESIS, ProjectStatus.MODERATION);
        fixtures.member(id, member.id(), "Member", MemberRole.MEMBER);

        postStatus(cast.faculty(), id, ProjectStatus.IDEA, "Clarify the goal").andExpect(status().isOk());

        mvc.perform(get("/api/projects/{id}", id).with(as(cast.leader())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.returnComment").value("Clarify the goal"))
                .andExpect(jsonPath("$.canEdit").value(true));
        mvc.perform(get("/api/projects/{id}", id).with(as(member)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.returnComment").doesNotExist())
                .andExpect(jsonPath("$.canEdit").value(false));

        postStatus(cast.leader(), id, ProjectStatus.MODERATION, null).andExpect(status().isOk());

        mvc.perform(get("/api/projects/{id}", id).with(as(cast.leader())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.returnComment").doesNotExist());
    }

    @Test
    void fr16_fr17_fr22_fr23_acceptanceStepsOneTwoAndFive() throws Exception {
        Cast cast = cast();
        long tag = fixtures.tag(TagKind.DOMAIN);
        String created = mvc.perform(post("/api/projects")
                        .with(csrf())
                        .with(as(cast.leader()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(ProjectJson.request(ProjectType.THESIS, fixtures.facultyUnit(),
                                ProjectJson.ru("Scenario"), ", \"tagIds\": [" + tag + "]")))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        long id = JsonPath.parse(created).read("$.id", Long.class);

        postStatus(cast.leader(), id, ProjectStatus.MODERATION, null).andExpect(status().isOk());
        mvc.perform(get("/api/projects/{id}", id)).andExpect(status().isNotFound());
        assertThat(queue(cast.faculty(), tag)).containsExactly(id);

        postStatus(cast.faculty(), id, ProjectStatus.IDEA, "Add the method").andExpect(status().isOk());
        postStatus(cast.leader(), id, ProjectStatus.MODERATION, null).andExpect(status().isOk());
        postStatus(cast.faculty(), id, ProjectStatus.RECRUITING, null).andExpect(status().isOk());
        assertThat(statusOf(id)).isEqualTo(ProjectStatus.RECRUITING);

        long thesis = project(cast, ProjectType.THESIS, ProjectStatus.MODERATION);
        long startup = project(cast, ProjectType.STARTUP, ProjectStatus.MODERATION);
        postStatus(cast.manager(), thesis, ProjectStatus.RECRUITING, null).andExpect(status().isNotFound());
        postStatus(cast.faculty(), startup, ProjectStatus.RECRUITING, null).andExpect(status().isNotFound());
        assertThat(statusOf(thesis)).isEqualTo(ProjectStatus.MODERATION);
        assertThat(statusOf(startup)).isEqualTo(ProjectStatus.MODERATION);
    }

    private ResultActions edit(TestUser account, long id, String json) throws Exception {
        return mvc.perform(put("/api/projects/{id}", id)
                .with(csrf())
                .with(as(account))
                .contentType(MediaType.APPLICATION_JSON)
                .content(json));
    }

    private Cast cast() {
        return new Cast(
                fixtures.user(Role.STUDENT),
                fixtures.user(Role.STUDENT),
                fixtures.user(Role.FACULTY_MODERATOR),
                fixtures.user(Role.INCUBATOR_MANAGER),
                fixtures.user(Role.ADMIN));
    }

    private long project(Cast cast, ProjectType type, ProjectStatus status) {
        long id = fixtures.project(cast.leader(), type, status, Visibility.INTERNAL);
        fixtures.member(id, cast.leader().id(), "Leader", MemberRole.LEADER);
        fixtures.translation(id, "ru", "Title", "Abstract");
        return id;
    }

    private ProjectStatus statusOf(long id) {
        return ProjectStatus.valueOf(jdbc.sql("SELECT status FROM project WHERE id = :id")
                .param("id", id)
                .query(String.class)
                .single());
    }

    private int logCount(long id) {
        return jdbc.sql("SELECT count(*) FROM audit_log WHERE entity_type = 'PROJECT' AND entity_id = :id "
                        + "AND action LIKE 'PROJECT_STATUS_%'")
                .param("id", id)
                .query(Integer.class)
                .single();
    }

    private List<Long> queue(TestUser account, long tag) throws Exception {
        String body = mvc.perform(get("/api/projects")
                        .param("status", "MODERATION")
                        .param("tagId", String.valueOf(tag))
                        .with(as(account)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.<List<Number>>read(body, "$.items[*].id").stream()
                .map(Number::longValue)
                .collect(Collectors.toList());
    }

    private Set<ProjectStatus> offeredTransitions(
            Cast cast,
            ProjectType type,
            ProjectStatus from,
            Actor actor
    ) throws Exception {
        long probe = project(cast, type, from);
        ResultActions card = mvc.perform(get("/api/projects/{id}", probe).with(as(cast.account(actor))));
        if (card.andReturn().getResponse().getStatus() == 404) {
            return EnumSet.noneOf(ProjectStatus.class);
        }
        String body = card.andReturn().getResponse().getContentAsString();
        List<String> names = JsonPath.read(body, "$.allowedTransitions");
        return names.stream().map(ProjectStatus::valueOf)
                .collect(Collectors.toCollection(() -> EnumSet.noneOf(ProjectStatus.class)));
    }

    private int expectedCode(Actor actor, ProjectType type, ProjectStatus from, ProjectStatus to) {
        if (!visible(actor, type, from)) {
            return 404;
        }
        Row row = SPEC.stream()
                .filter(candidate -> candidate.from() == from && candidate.to() == to)
                .findFirst()
                .orElse(null);
        if (row == null) {
            return 409;
        }
        return permitted(row, actor, type, from) ? 200 : 403;
    }

    private static boolean visible(Actor actor, ProjectType type, ProjectStatus status) {
        boolean published = status != ProjectStatus.IDEA && status != ProjectStatus.MODERATION;
        return actor == Actor.LEADER || responsible(actor, type, status) || published;
    }

    private static boolean permitted(Row row, Actor actor, ProjectType type, ProjectStatus from) {
        boolean responsible = responsible(actor, type, from);
        return switch (row.who()) {
            case LEADER -> actor == Actor.LEADER;
            case LEADER_OR_RESPONSIBLE -> actor == Actor.LEADER || responsible;
            case RESPONSIBLE -> responsible;
            case MANAGER_OR_ADMIN -> actor == Actor.INCUBATOR_MANAGER || actor == Actor.ADMIN;
        };
    }

    private static boolean responsible(Actor actor, ProjectType type, ProjectStatus status) {
        boolean startupTrack = type == ProjectType.STARTUP || status == ProjectStatus.STARTUP;
        return switch (actor) {
            case ADMIN -> true;
            case INCUBATOR_MANAGER -> startupTrack;
            case FACULTY_MODERATOR -> !startupTrack;
            case LEADER, OTHER_STUDENT -> false;
        };
    }

    private ResultActions postStatus(TestUser account, long id, ProjectStatus to, String comment) throws Exception {
        return postStatusWithVersion(account, id, to, comment, version(id));
    }

    private ResultActions postStatusWithVersion(
            TestUser account,
            long id,
            ProjectStatus to,
            String comment,
            Long version
    ) throws Exception {
        String commentField = comment == null ? "" : ", \"comment\": \"" + comment + "\"";
        String versionField = version == null ? "" : ", \"version\": " + version;
        return mvc.perform(post("/api/projects/{id}/status", id)
                .with(csrf())
                .with(as(account))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\": \"" + to.name() + "\"" + commentField + versionField + "}"));
    }

    private long version(long id) {
        return jdbc.sql("SELECT version FROM project WHERE id = :id").param("id", id).query(Long.class).single();
    }

    private static RequestPostProcessor as(TestUser account) {
        if (account == null) {
            return request -> request;
        }
        return user(account.email());
    }
}
