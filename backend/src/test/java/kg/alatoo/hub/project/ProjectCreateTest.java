package kg.alatoo.hub.project;

import com.jayway.jsonpath.JsonPath;
import kg.alatoo.hub.PostgresTestConfig;
import kg.alatoo.hub.project.ProjectFixtures.TestUser;
import kg.alatoo.hub.user.Role;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Import(PostgresTestConfig.class)
class ProjectCreateTest {

    private static final String RU_TRANSLATION = "{\"ru\": {\"title\": \"Тема проекта\", \"abstract\": \"Описание проекта\"}}";

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ProjectFixtures fixtures;

    @Autowired
    private JdbcClient jdbc;

    @Test
    void fr10_studentCreatesIdeaSubmittedByThemselvesAsLeader() throws Exception {
        TestUser student = fixtures.user(Role.STUDENT);
        long unit = fixtures.facultyUnit();

        ResultActions result = createProject(student, payload(ProjectType.THESIS, unit, RU_TRANSLATION, ""))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("IDEA"))
                .andExpect(jsonPath("$.source").value("SUBMISSION"))
                .andExpect(jsonPath("$.members[0].role").value("LEADER"));
        long id = JsonPath.parse(result.andReturn().getResponse().getContentAsString()).read("$.id", Long.class);

        Integer leaders = jdbc.sql("SELECT count(*) FROM project_member WHERE project_id = :id AND user_id = :user AND role = 'LEADER'")
                .param("id", id)
                .param("user", student.id())
                .query(Integer.class)
                .single();
        assertThat(leaders).isEqualTo(1);
    }

    @Test
    void fr10_studentCannotSetStatusOrMembers() throws Exception {
        TestUser student = fixtures.user(Role.STUDENT);
        long unit = fixtures.facultyUnit();

        createProject(student, payload(ProjectType.THESIS, unit, RU_TRANSLATION, ", \"status\": \"RECRUITING\""))
                .andExpect(status().isBadRequest());
        createProject(student, payload(ProjectType.THESIS, unit, RU_TRANSLATION,
                ", \"members\": [{\"fullName\": \"Someone\", \"role\": \"MEMBER\"}]"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void fr10_otherSignedInRolesCannotCreateProjects() throws Exception {
        long unit = fixtures.facultyUnit();
        for (Role role : new Role[]{Role.SUPERVISOR, Role.PARTNER}) {
            TestUser account = fixtures.user(role);
            createProject(account, payload(ProjectType.THESIS, unit, RU_TRANSLATION, ", \"status\": \"RECRUITING\""))
                    .andExpect(status().isForbidden());
        }
    }

    @Test
    void fr10_guestCannotCreateProjects() throws Exception {
        long unit = fixtures.facultyUnit();

        createProject(null, payload(ProjectType.THESIS, unit, RU_TRANSLATION, ""))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void fr11_facultyModeratorCreatesManualProjectWithPlainMemberNames() throws Exception {
        TestUser moderator = fixtures.user(Role.FACULTY_MODERATOR);
        long unit = fixtures.facultyUnit();

        createProject(moderator, payload(ProjectType.THESIS, unit, RU_TRANSLATION,
                ", \"status\": \"RECRUITING\", \"members\": [{\"fullName\": \"Plain Name\", \"role\": \"LEADER\"}]"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.source").value("MANUAL"))
                .andExpect(jsonPath("$.status").value("RECRUITING"))
                .andExpect(jsonPath("$.members[0].fullName").value("Plain Name"));
    }

    @Test
    void fr11_moderatorCannotCreateProjectsOutsideTheirResponsibility() throws Exception {
        TestUser faculty = fixtures.user(Role.FACULTY_MODERATOR);
        TestUser manager = fixtures.user(Role.INCUBATOR_MANAGER);
        long unit = fixtures.facultyUnit();
        long center = fixtures.centerUnit();

        createProject(faculty, payload(ProjectType.STARTUP, unit, RU_TRANSLATION, ", \"status\": \"RECRUITING\""))
                .andExpect(status().isForbidden());
        createProject(faculty, payload(ProjectType.THESIS, unit, RU_TRANSLATION, ", \"status\": \"STARTUP\""))
                .andExpect(status().isForbidden());
        createProject(manager, payload(ProjectType.THESIS, unit, RU_TRANSLATION, ", \"status\": \"RECRUITING\""))
                .andExpect(status().isForbidden());
        createProject(manager, payload(ProjectType.STARTUP, center, RU_TRANSLATION, ", \"status\": \"RECRUITING\""))
                .andExpect(status().isCreated());
    }

    @Test
    void fr11_adminCanCreateAnyProject() throws Exception {
        TestUser admin = fixtures.user(Role.ADMIN);
        long unit = fixtures.facultyUnit();

        createProject(admin, payload(ProjectType.STARTUP, unit, RU_TRANSLATION, ", \"status\": \"RECRUITING\""))
                .andExpect(status().isCreated());
    }

    @Test
    void fr11_moderatorCannotCreateProjectsInIdeaOrModeration() throws Exception {
        TestUser moderator = fixtures.user(Role.FACULTY_MODERATOR);
        TestUser admin = fixtures.user(Role.ADMIN);
        long unit = fixtures.facultyUnit();

        for (TestUser account : new TestUser[]{moderator, admin}) {
            createProject(account, payload(ProjectType.THESIS, unit, RU_TRANSLATION, ", \"status\": \"IDEA\""))
                    .andExpect(status().isBadRequest());
            createProject(account, payload(ProjectType.THESIS, unit, RU_TRANSLATION, ", \"status\": \"MODERATION\""))
                    .andExpect(status().isBadRequest());
        }
    }

    @Test
    void fr11_moderatorMustSendStatusAndAtMostOneLeader() throws Exception {
        TestUser moderator = fixtures.user(Role.FACULTY_MODERATOR);
        long unit = fixtures.facultyUnit();

        createProject(moderator, payload(ProjectType.THESIS, unit, RU_TRANSLATION, ""))
                .andExpect(status().isBadRequest());
        createProject(moderator, payload(ProjectType.THESIS, unit, RU_TRANSLATION,
                ", \"status\": \"RECRUITING\", \"members\": ["
                        + "{\"fullName\": \"A\", \"role\": \"LEADER\"}, {\"fullName\": \"B\", \"role\": \"LEADER\"}]"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void fr11_supervisorMustBeAUserWithSupervisorRoleAndIsLinkedByAccount() throws Exception {
        TestUser moderator = fixtures.user(Role.FACULTY_MODERATOR);
        TestUser notSupervisor = fixtures.user(Role.STUDENT);
        TestUser supervisor = fixtures.user(Role.SUPERVISOR);
        long unit = fixtures.facultyUnit();

        createProject(moderator, payload(ProjectType.THESIS, unit, RU_TRANSLATION,
                ", \"status\": \"RECRUITING\", \"supervisorId\": " + notSupervisor.id()))
                .andExpect(status().isBadRequest());
        ResultActions created = createProject(moderator, payload(ProjectType.THESIS, unit, RU_TRANSLATION,
                ", \"status\": \"RECRUITING\", \"supervisorId\": " + supervisor.id()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.members[0].role").value("SUPERVISOR"));
        assertThat(created.andReturn().getResponse().getContentAsString()).doesNotContain("userId");
        long id = JsonPath.parse(created.andReturn().getResponse().getContentAsString()).read("$.id", Long.class);
        Long linked = jdbc.sql("SELECT user_id FROM project_member WHERE project_id = :id AND role = 'SUPERVISOR'")
                .param("id", id)
                .query(Long.class)
                .single();
        assertThat(linked).isEqualTo(supervisor.id());
    }

    @Test
    void fr11_unknownUnitProgramOrTagIsBadRequest() throws Exception {
        TestUser moderator = fixtures.user(Role.ADMIN);
        long unit = fixtures.facultyUnit();
        long otherUnitProgram = fixtures.program(fixtures.centerUnit());
        String status = ", \"status\": \"RECRUITING\"";

        createProject(moderator, payload(ProjectType.THESIS, 999_999_999L, RU_TRANSLATION, status))
                .andExpect(status().isBadRequest());
        createProject(moderator, payload(ProjectType.THESIS, unit, RU_TRANSLATION,
                status + ", \"programId\": 999999999"))
                .andExpect(status().isBadRequest());
        createProject(moderator, payload(ProjectType.THESIS, unit, RU_TRANSLATION,
                status + ", \"programId\": " + otherUnitProgram))
                .andExpect(status().isBadRequest());
        createProject(moderator, payload(ProjectType.THESIS, unit, RU_TRANSLATION,
                status + ", \"tagIds\": [999999999]"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void fr12_atLeastOneTranslationIsRequired() throws Exception {
        TestUser student = fixtures.user(Role.STUDENT);
        long unit = fixtures.facultyUnit();

        createProject(student, payload(ProjectType.THESIS, unit, "{}", ""))
                .andExpect(status().isBadRequest());
        createProject(student, "{\"type\": \"THESIS\", \"year\": 2026, \"unitId\": " + unit + "}")
                .andExpect(status().isBadRequest());
    }

    @Test
    void fr12_blankOrOversizedTitleOrAbstractIsRejected() throws Exception {
        TestUser student = fixtures.user(Role.STUDENT);
        long unit = fixtures.facultyUnit();
        String longTitle = "t".repeat(301);
        String longAbstract = "a".repeat(5001);

        createProject(student, payload(ProjectType.THESIS, unit, "{\"en\": {\"title\": \" \", \"abstract\": \"Text\"}}", ""))
                .andExpect(status().isBadRequest());
        createProject(student, payload(ProjectType.THESIS, unit, "{\"en\": {\"title\": \"Title\", \"abstract\": \"\"}}", ""))
                .andExpect(status().isBadRequest());
        createProject(student, payload(ProjectType.THESIS, unit,
                "{\"en\": {\"title\": \"" + longTitle + "\", \"abstract\": \"Text\"}}", ""))
                .andExpect(status().isBadRequest());
        createProject(student, payload(ProjectType.THESIS, unit,
                "{\"en\": {\"title\": \"Title\", \"abstract\": \"" + longAbstract + "\"}}", ""))
                .andExpect(status().isBadRequest());
    }

    @Test
    void fr12_kyrgyzOnlyTranslationIsEnough() throws Exception {
        TestUser student = fixtures.user(Role.STUDENT);
        long unit = fixtures.facultyUnit();

        createProject(student, payload(ProjectType.THESIS, unit, "{\"ky\": {\"title\": \"Долбоор\", \"abstract\": \"Сүрөттөмө\"}}", ""))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.translations.ky.title").value("Долбоор"));
    }

    @Test
    void fr13_publicNeedsConsentAndStoresItsTime() throws Exception {
        TestUser student = fixtures.user(Role.STUDENT);
        long unit = fixtures.facultyUnit();

        createProject(student, payload(ProjectType.THESIS, unit, RU_TRANSLATION, ", \"visibility\": \"PUBLIC\""))
                .andExpect(status().isBadRequest());
        ResultActions created = createProject(student, payload(ProjectType.THESIS, unit, RU_TRANSLATION,
                ", \"visibility\": \"PUBLIC\", \"publicConsent\": true"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.visibility").value("PUBLIC"));
        long id = JsonPath.parse(created.andReturn().getResponse().getContentAsString()).read("$.id", Long.class);
        Object consentAt = jdbc.sql("SELECT public_consent_at FROM project WHERE id = :id")
                .param("id", id)
                .query((rs, row) -> rs.getObject("public_consent_at"))
                .list()
                .get(0);
        assertThat(consentAt).isNotNull();
    }

    @Test
    void fr13_defaultVisibilityIsInternalAndNoConsentTimeIsStored() throws Exception {
        TestUser student = fixtures.user(Role.STUDENT);
        long unit = fixtures.facultyUnit();

        ResultActions created = createProject(student, payload(ProjectType.THESIS, unit, RU_TRANSLATION, ", \"publicConsent\": true"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.visibility").value("INTERNAL"));
        long id = JsonPath.parse(created.andReturn().getResponse().getContentAsString()).read("$.id", Long.class);
        Object consentAt = jdbc.sql("SELECT public_consent_at FROM project WHERE id = :id")
                .param("id", id)
                .query((rs, row) -> rs.getObject("public_consent_at"))
                .list()
                .get(0);
        assertThat(consentAt).isNull();
    }

    @Test
    void fr15_parentMustBeOpenForContinuation() throws Exception {
        TestUser student = fixtures.user(Role.STUDENT);
        TestUser admin = fixtures.user(Role.ADMIN);
        long unit = fixtures.facultyUnit();
        long recruiting = fixtures.project(admin, ProjectType.THESIS, ProjectStatus.RECRUITING, Visibility.PUBLIC);

        createProject(student, payload(ProjectType.THESIS, unit, RU_TRANSLATION, ", \"parentProjectId\": " + recruiting))
                .andExpect(status().isBadRequest());
    }

    @Test
    void fr15_parentMustBeVisibleToTheAuthor() throws Exception {
        TestUser student = fixtures.user(Role.STUDENT);
        TestUser admin = fixtures.user(Role.ADMIN);
        long unit = fixtures.facultyUnit();
        long hiddenParent = fixtures.project(admin, ProjectType.THESIS, ProjectStatus.OPEN_FOR_CONTINUATION, Visibility.HIDDEN);

        createProject(student, payload(ProjectType.THESIS, unit, RU_TRANSLATION, ", \"parentProjectId\": " + hiddenParent))
                .andExpect(status().isBadRequest());
    }

    @Test
    void fr15_visibleOpenParentIsLinked() throws Exception {
        TestUser student = fixtures.user(Role.STUDENT);
        TestUser admin = fixtures.user(Role.ADMIN);
        long unit = fixtures.facultyUnit();
        long parent = fixtures.project(admin, ProjectType.THESIS, ProjectStatus.OPEN_FOR_CONTINUATION, Visibility.PUBLIC);

        createProject(student, payload(ProjectType.THESIS, unit, RU_TRANSLATION, ", \"parentProjectId\": " + parent))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.parentProjectId").value(parent));
    }

    @Test
    void fr15_cardShowsNoParentTheViewerCannotSee() throws Exception {
        TestUser moderator = fixtures.user(Role.FACULTY_MODERATOR);
        TestUser admin = fixtures.user(Role.ADMIN);
        TestUser student = fixtures.user(Role.STUDENT);
        long unit = fixtures.facultyUnit();
        long internalParent = fixtures.project(admin, ProjectType.THESIS, ProjectStatus.OPEN_FOR_CONTINUATION, Visibility.INTERNAL);

        ResultActions created = createProject(moderator, payload(ProjectType.THESIS, unit, RU_TRANSLATION,
                ", \"status\": \"RECRUITING\", \"visibility\": \"PUBLIC\", \"publicConsent\": true, \"parentProjectId\": "
                        + internalParent))
                .andExpect(status().isCreated());
        long child = JsonPath.parse(created.andReturn().getResponse().getContentAsString()).read("$.id", Long.class);

        String guestView = mvc.perform(get(
                        "/api/projects/{id}", child))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(JsonPath.<Object>read(guestView, "$.parentProjectId")).isNull();

        String studentView = mvc.perform(get(
                        "/api/projects/{id}", child).with(as(student)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(JsonPath.<Number>read(studentView, "$.parentProjectId").longValue()).isEqualTo(internalParent);
    }

    @Test
    void fr8_attachmentUrlMustBeHttpOrHttps() throws Exception {
        TestUser student = fixtures.user(Role.STUDENT);
        long unit = fixtures.facultyUnit();

        createProject(student, payload(ProjectType.THESIS, unit, RU_TRANSLATION,
                ", \"attachments\": [{\"kind\": \"GITHUB\", \"url\": \"ftp://example.org/repo\", \"internal\": false}]"))
                .andExpect(status().isBadRequest());
        createProject(student, payload(ProjectType.THESIS, unit, RU_TRANSLATION,
                ", \"attachments\": [{\"kind\": \"DEMO\", \"url\": \"javascript:alert(1)\", \"internal\": false}]"))
                .andExpect(status().isBadRequest());
        createProject(student, payload(ProjectType.THESIS, unit, RU_TRANSLATION,
                ", \"attachments\": [{\"kind\": \"GITHUB\", \"url\": \"https://github.com/example/repo\", \"internal\": false}]"))
                .andExpect(status().isCreated());
    }

    @Test
    void fr8_thesisTextIsStoredInternalWhateverTheRequestSays() throws Exception {
        TestUser student = fixtures.user(Role.STUDENT);
        long unit = fixtures.facultyUnit();

        ResultActions created = createProject(student, payload(ProjectType.THESIS, unit, RU_TRANSLATION,
                ", \"attachments\": [{\"kind\": \"THESIS_TEXT\", \"url\": \"https://files.example.edu/t.pdf\", \"internal\": false}]"))
                .andExpect(status().isCreated());
        long id = JsonPath.parse(created.andReturn().getResponse().getContentAsString()).read("$.id", Long.class);
        Boolean internal = jdbc.sql("SELECT internal FROM attachment WHERE project_id = :id AND kind = 'THESIS_TEXT'")
                .param("id", id)
                .query(Boolean.class)
                .single();
        assertThat(internal).isTrue();
    }

    @Test
    void fr11_nullMemberOrAttachmentElementIsBadRequest() throws Exception {
        TestUser faculty = fixtures.user(Role.FACULTY_MODERATOR);
        long unit = fixtures.facultyUnit();

        createProject(faculty, payload(ProjectType.THESIS, unit, RU_TRANSLATION,
                ", \"status\": \"RECRUITING\", \"members\": [null]"))
                .andExpect(status().isBadRequest());
        createProject(faculty, payload(ProjectType.THESIS, unit, RU_TRANSLATION,
                ", \"status\": \"RECRUITING\", \"attachments\": [null]"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void fr17_creatingProjectWritesOneLogEntryInTheSameCall() throws Exception {
        TestUser student = fixtures.user(Role.STUDENT);
        long unit = fixtures.facultyUnit();

        ResultActions created = createProject(student, payload(ProjectType.THESIS, unit, RU_TRANSLATION, ""))
                .andExpect(status().isCreated());
        long id = JsonPath.parse(created.andReturn().getResponse().getContentAsString()).read("$.id", Long.class);

        Integer entries = jdbc.sql("SELECT count(*) FROM audit_log WHERE entity_type = 'PROJECT' AND entity_id = :id "
                        + "AND action = 'PROJECT_CREATED' AND actor_id = :actor")
                .param("id", id)
                .param("actor", student.id())
                .query(Integer.class)
                .single();
        assertThat(entries).isEqualTo(1);
    }

    private ResultActions createProject(TestUser account, String json) throws Exception {
        return mvc.perform(post("/api/projects")
                .with(csrf())
                .with(as(account))
                .contentType(MediaType.APPLICATION_JSON)
                .content(json));
    }

    private static RequestPostProcessor as(TestUser account) {
        if (account == null) {
            return request -> request;
        }
        return user(account.email());
    }

    private static String payload(ProjectType type, long unitId, String translations, String extra) {
        return "{\"type\": \"" + type.name() + "\", \"year\": 2026, \"unitId\": " + unitId
                + ", \"translations\": " + translations + extra + "}";
    }

    @Test
    void fr10_projectCannotBeCreatedInAnInactiveUnit() throws Exception {
        TestUser student = fixtures.user(Role.STUDENT);
        long unit = fixtures.facultyUnit();
        setActive(false, unit);
        try {
            createProject(student, payload(ProjectType.THESIS, unit, RU_TRANSLATION, ""))
                    .andExpect(status().isBadRequest());
        } finally {
            setActive(true, unit);
        }
    }

    private void setActive(boolean active, long... units) {
        for (long unit : units) {
            jdbc.sql("UPDATE unit SET active = :active WHERE id = :unit")
                    .param("active", active)
                    .param("unit", unit)
                    .update();
        }
    }
}
