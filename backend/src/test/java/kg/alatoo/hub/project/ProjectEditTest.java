package kg.alatoo.hub.project;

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

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Import(PostgresTestConfig.class)
class ProjectEditTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ProjectFixtures fixtures;

    @Autowired
    private JdbcClient jdbc;

    @Test
    void fr14_leaderEditsWhileIdeaRecruitingOrInProgress() throws Exception {
        long unit = fixtures.facultyUnit();
        for (ProjectStatus status : List.of(ProjectStatus.IDEA, ProjectStatus.RECRUITING, ProjectStatus.IN_PROGRESS)) {
            TestUser leader = fixtures.user(Role.STUDENT);
            long id = ledProject(leader, ProjectType.THESIS, status, Visibility.INTERNAL);

            edit(leader, id, ProjectJson.request(ProjectType.THESIS, unit, ProjectJson.ru("Edited " + status),
                            ", \"version\": " + version(id)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.translations.ru.title").value("Edited " + status))
                    .andExpect(jsonPath("$.version").value(version(id)));
        }
    }

    @Test
    void fr14_leaderIsForbiddenInModerationAndLaterStatuses() throws Exception {
        long unit = fixtures.facultyUnit();
        List<ProjectStatus> closed = List.of(
                ProjectStatus.MODERATION, ProjectStatus.DEFENDED, ProjectStatus.OPEN_FOR_CONTINUATION,
                ProjectStatus.STARTUP, ProjectStatus.ARCHIVED);
        for (ProjectStatus status : closed) {
            TestUser leader = fixtures.user(Role.STUDENT);
            long id = ledProject(leader, ProjectType.THESIS, status, Visibility.INTERNAL);

            edit(leader, id, ProjectJson.request(ProjectType.THESIS, unit, ProjectJson.ru("Nope"),
                            ", \"version\": " + version(id)))
                    .andExpect(status().isForbidden());
        }
    }

    @Test
    void fr14_responsibleModeratorEditsInEveryStatusOfHerType() throws Exception {
        TestUser faculty = fixtures.user(Role.FACULTY_MODERATOR);
        long unit = fixtures.facultyUnit();
        for (ProjectStatus status : ProjectStatus.values()) {
            TestUser leader = fixtures.user(Role.STUDENT);
            long id = ledProject(leader, ProjectType.THESIS, status, Visibility.INTERNAL);
            int expected = status == ProjectStatus.STARTUP ? 403 : 200;

            edit(faculty, id, ProjectJson.request(ProjectType.THESIS, unit, ProjectJson.ru("By moderator"),
                            ", \"version\": " + version(id)))
                    .andExpect(status().is(expected));
        }
    }

    @Test
    void fr14_otherStudentIsForbiddenOnVisibleAndNotFoundOnInvisibleProject() throws Exception {
        TestUser leader = fixtures.user(Role.STUDENT);
        TestUser other = fixtures.user(Role.STUDENT);
        long unit = fixtures.facultyUnit();
        long visible = ledProject(leader, ProjectType.THESIS, ProjectStatus.RECRUITING, Visibility.PUBLIC);
        long invisible = ledProject(leader, ProjectType.THESIS, ProjectStatus.IDEA, Visibility.INTERNAL);
        String json = ProjectJson.request(ProjectType.THESIS, unit, ProjectJson.ru("Other"), ", \"version\": 0");

        edit(other, visible, json).andExpect(status().isForbidden());
        edit(other, invisible, json).andExpect(status().isNotFound());
    }

    @Test
    void fr14_partnerSeeingPublicProjectIsForbidden() throws Exception {
        TestUser leader = fixtures.user(Role.STUDENT);
        TestUser partner = fixtures.user(Role.PARTNER);
        long unit = fixtures.facultyUnit();
        long id = ledProject(leader, ProjectType.THESIS, ProjectStatus.RECRUITING, Visibility.PUBLIC);

        edit(partner, id, ProjectJson.request(ProjectType.THESIS, unit, ProjectJson.ru("Partner"),
                        ", \"version\": " + version(id)))
                .andExpect(status().isForbidden());
    }

    @Test
    void fr14_guestIsUnauthorized() throws Exception {
        TestUser leader = fixtures.user(Role.STUDENT);
        long unit = fixtures.facultyUnit();
        long id = ledProject(leader, ProjectType.THESIS, ProjectStatus.RECRUITING, Visibility.PUBLIC);

        edit(null, id, ProjectJson.request(ProjectType.THESIS, unit, ProjectJson.ru("Guest"),
                        ", \"version\": " + version(id)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void fr14_staleVersionIsConflictAndWritesNothing() throws Exception {
        TestUser leader = fixtures.user(Role.STUDENT);
        long unit = fixtures.facultyUnit();
        long id = ledProject(leader, ProjectType.THESIS, ProjectStatus.IDEA, Visibility.INTERNAL);

        edit(leader, id, ProjectJson.request(ProjectType.THESIS, unit, ProjectJson.ru("Stale"),
                        ", \"version\": 999"))
                .andExpect(status().isConflict());

        assertThat(jdbc.sql("SELECT title FROM project_translation WHERE project_id = :id AND lang = 'ru'")
                .param("id", id).query(String.class).single()).isEqualTo("Old");
        assertThat(auditCount(id, "PROJECT_EDITED")).isZero();
    }

    @Test
    void fr14_missingVersionIsBadRequest() throws Exception {
        TestUser leader = fixtures.user(Role.STUDENT);
        long unit = fixtures.facultyUnit();
        long id = ledProject(leader, ProjectType.THESIS, ProjectStatus.IDEA, Visibility.INTERNAL);

        edit(leader, id, ProjectJson.request(ProjectType.THESIS, unit, ProjectJson.ru("No version"), ""))
                .andExpect(status().isBadRequest());
    }

    @Test
    void fr14_statusAndParentAreIgnoredOnEdit() throws Exception {
        TestUser leader = fixtures.user(Role.STUDENT);
        long unit = fixtures.facultyUnit();
        long id = ledProject(leader, ProjectType.THESIS, ProjectStatus.IDEA, Visibility.INTERNAL);

        edit(leader, id, ProjectJson.request(ProjectType.THESIS, unit, ProjectJson.ru("Ignored"),
                        ", \"version\": " + version(id) + ", \"status\": \"ARCHIVED\", \"parentProjectId\": 999999999"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("IDEA"))
                .andExpect(jsonPath("$.parentProjectId").doesNotExist());
    }

    @Test
    void fr14_typeChangesOnlyInIdea() throws Exception {
        TestUser leader = fixtures.user(Role.STUDENT);
        long unit = fixtures.facultyUnit();
        long recruiting = ledProject(leader, ProjectType.THESIS, ProjectStatus.RECRUITING, Visibility.INTERNAL);
        long idea = ledProject(leader, ProjectType.THESIS, ProjectStatus.IDEA, Visibility.INTERNAL);

        edit(leader, recruiting, ProjectJson.request(ProjectType.RESEARCH, unit, ProjectJson.ru("Type"),
                        ", \"version\": " + version(recruiting)))
                .andExpect(status().isBadRequest());
        edit(leader, idea, ProjectJson.request(ProjectType.RESEARCH, unit, ProjectJson.ru("Type"),
                        ", \"version\": " + version(idea)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.type").value("RESEARCH"));
    }

    @Test
    void fr14_moderatorChangesTypeOnlyToATypeTheyAreResponsibleFor() throws Exception {
        TestUser faculty = fixtures.user(Role.FACULTY_MODERATOR);
        TestUser leader = fixtures.user(Role.STUDENT);
        long unit = fixtures.facultyUnit();
        long id = ledProject(leader, ProjectType.THESIS, ProjectStatus.IDEA, Visibility.INTERNAL);

        edit(faculty, id, ProjectJson.request(ProjectType.STARTUP, unit, ProjectJson.ru("Moderator"),
                        ", \"version\": " + version(id)))
                .andExpect(status().isForbidden());
        edit(faculty, id, ProjectJson.request(ProjectType.RESEARCH, unit, ProjectJson.ru("Moderator"),
                        ", \"version\": " + version(id)))
                .andExpect(status().isOk());
    }

    @Test
    void fr14_sourceCreatorAndCreationTimeNeverChange() throws Exception {
        TestUser leader = fixtures.user(Role.STUDENT);
        long unit = fixtures.facultyUnit();
        long id = ledProject(leader, ProjectType.THESIS, ProjectStatus.IDEA, Visibility.INTERNAL);
        List<Object> before = core(id);

        edit(leader, id, ProjectJson.request(ProjectType.THESIS, unit, ProjectJson.ru("Core"),
                        ", \"version\": " + version(id)))
                .andExpect(status().isOk());

        assertThat(core(id).subList(0, 3)).isEqualTo(before.subList(0, 3));
    }

    @Test
    void fr14_publicConsentIsNeededOnlyWhenTheProjectBecomesPublic() throws Exception {
        TestUser leader = fixtures.user(Role.STUDENT);
        long unit = fixtures.facultyUnit();
        long id = ledProject(leader, ProjectType.THESIS, ProjectStatus.IDEA, Visibility.INTERNAL);

        edit(leader, id, ProjectJson.request(ProjectType.THESIS, unit, ProjectJson.ru("Public"),
                        ", \"version\": " + version(id) + ", \"visibility\": \"PUBLIC\""))
                .andExpect(status().isBadRequest());
        edit(leader, id, ProjectJson.request(ProjectType.THESIS, unit, ProjectJson.ru("Public"),
                        ", \"version\": " + version(id) + ", \"visibility\": \"PUBLIC\", \"publicConsent\": true"))
                .andExpect(status().isOk());
        Object consentAt = consentAt(id);
        assertThat(consentAt).isNotNull();

        edit(leader, id, ProjectJson.request(ProjectType.THESIS, unit, ProjectJson.ru("Public again"),
                        ", \"version\": " + version(id) + ", \"visibility\": \"PUBLIC\""))
                .andExpect(status().isOk());
        assertThat(consentAt(id)).isEqualTo(consentAt);

        edit(leader, id, ProjectJson.request(ProjectType.THESIS, unit, ProjectJson.ru("Internal"),
                        ", \"version\": " + version(id) + ", \"visibility\": \"INTERNAL\""))
                .andExpect(status().isOk());
        assertThat(consentAt(id)).isNull();
    }

    @Test
    void fr14_onlyTheLeaderWithAnAccountMakesAProjectPublic() throws Exception {
        TestUser faculty = fixtures.user(Role.FACULTY_MODERATOR);
        TestUser leader = fixtures.user(Role.STUDENT);
        long unit = fixtures.facultyUnit();
        long id = ledProject(leader, ProjectType.THESIS, ProjectStatus.IDEA, Visibility.INTERNAL);

        mvc.perform(get("/api/projects/{id}", id).with(as(faculty)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.canMakePublic").value(false));
        edit(faculty, id, ProjectJson.request(ProjectType.THESIS, unit, ProjectJson.ru("Moderator"),
                        ", \"version\": " + version(id) + ", \"visibility\": \"PUBLIC\", \"publicConsent\": true"))
                .andExpect(status().isForbidden());
        assertThat(visibility(id)).isEqualTo("INTERNAL");

        mvc.perform(get("/api/projects/{id}", id).with(as(leader)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.canMakePublic").value(true));
        edit(leader, id, ProjectJson.request(ProjectType.THESIS, unit, ProjectJson.ru("Leader"),
                        ", \"version\": " + version(id) + ", \"visibility\": \"PUBLIC\", \"publicConsent\": true"))
                .andExpect(status().isOk());
        assertThat(visibility(id)).isEqualTo("PUBLIC");
    }

    @Test
    void fr14_responsibleModeratorMakesPublicOnlyWithConsentWhenThereIsNoLeaderAccount() throws Exception {
        TestUser faculty = fixtures.user(Role.FACULTY_MODERATOR);
        long unit = fixtures.facultyUnit();
        long id = fixtures.project(faculty, ProjectType.THESIS, ProjectStatus.IDEA, Visibility.INTERNAL);
        fixtures.member(id, null, "Manual Author", MemberRole.LEADER);
        fixtures.translation(id, "ru", "Old", "Old abstract");

        mvc.perform(get("/api/projects/{id}", id).with(as(faculty)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.canMakePublic").value(true));
        edit(faculty, id, ProjectJson.request(ProjectType.THESIS, unit, ProjectJson.ru("Manual"),
                        ", \"version\": " + version(id) + ", \"visibility\": \"PUBLIC\""))
                .andExpect(status().isBadRequest());
        edit(faculty, id, ProjectJson.request(ProjectType.THESIS, unit, ProjectJson.ru("Manual"),
                        ", \"version\": " + version(id) + ", \"visibility\": \"PUBLIC\", \"publicConsent\": true"))
                .andExpect(status().isOk());
        assertThat(visibility(id)).isEqualTo("PUBLIC");
    }

    @Test
    void fr14_moderatorKeepsAnAlreadyPublicProjectWithoutChangingItsConsent() throws Exception {
        TestUser faculty = fixtures.user(Role.FACULTY_MODERATOR);
        TestUser leader = fixtures.user(Role.STUDENT);
        long unit = fixtures.facultyUnit();
        long id = ledProject(leader, ProjectType.THESIS, ProjectStatus.IDEA, Visibility.PUBLIC);
        Object consent = consentAt(id);

        mvc.perform(get("/api/projects/{id}", id).with(as(faculty)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.canMakePublic").value(false));
        edit(faculty, id, ProjectJson.request(ProjectType.THESIS, unit, ProjectJson.ru("Moderator"),
                        ", \"version\": " + version(id) + ", \"visibility\": \"PUBLIC\""))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.visibility").value("PUBLIC"));
        assertThat(consentAt(id)).isEqualTo(consent);
    }

    @Test
    void fr14_leaderCannotSendMembersAndModeratorReplacesOnlyUnlinkedOnes() throws Exception {
        TestUser faculty = fixtures.user(Role.FACULTY_MODERATOR);
        TestUser leader = fixtures.user(Role.STUDENT);
        TestUser second = fixtures.user(Role.STUDENT);
        long unit = fixtures.facultyUnit();
        long id = ledProject(leader, ProjectType.THESIS, ProjectStatus.IDEA, Visibility.INTERNAL);
        fixtures.member(id, second.id(), "Second Student", MemberRole.MEMBER);
        fixtures.member(id, null, "Old Unlinked", MemberRole.MEMBER);

        edit(leader, id, ProjectJson.request(ProjectType.THESIS, unit, ProjectJson.ru("Leader"),
                        ", \"version\": " + version(id) + ", \"members\": []"))
                .andExpect(status().isBadRequest());

        edit(faculty, id, ProjectJson.request(ProjectType.THESIS, unit, ProjectJson.ru("Moderator"),
                        ", \"version\": " + version(id)
                                + ", \"members\": [{\"fullName\": \"New Unlinked\", \"role\": \"MEMBER\"}]"))
                .andExpect(status().isOk());
        assertThat(memberNames(id)).containsExactlyInAnyOrder(
                "Leader " + leader.id(), "Second Student", "New Unlinked");

        edit(faculty, id, ProjectJson.request(ProjectType.THESIS, unit, ProjectJson.ru("Two leaders"),
                        ", \"version\": " + version(id) + ", \"members\": ["
                                + "{\"fullName\": \"A\", \"role\": \"LEADER\"}, {\"fullName\": \"B\", \"role\": \"LEADER\"}]"))
                .andExpect(status().isBadRequest());
        edit(faculty, id, ProjectJson.request(ProjectType.THESIS, unit, ProjectJson.ru("Second leader"),
                        ", \"version\": " + version(id) + ", \"members\": ["
                                + "{\"fullName\": \"A\", \"role\": \"LEADER\"}]"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void fr14_supervisorIsReplacedAccordingToSupervisorId() throws Exception {
        TestUser leader = fixtures.user(Role.STUDENT);
        TestUser firstSupervisor = fixtures.user(Role.SUPERVISOR);
        TestUser secondSupervisor = fixtures.user(Role.SUPERVISOR);
        long unit = fixtures.facultyUnit();
        long id = ledProject(leader, ProjectType.THESIS, ProjectStatus.IDEA, Visibility.INTERNAL);
        fixtures.member(id, firstSupervisor.id(), "First Supervisor", MemberRole.SUPERVISOR);

        edit(leader, id, ProjectJson.request(ProjectType.THESIS, unit, ProjectJson.ru("Sup"),
                        ", \"version\": " + version(id) + ", \"supervisorId\": " + secondSupervisor.id()))
                .andExpect(status().isOk());
        assertThat(linkedSupervisors(id)).containsExactly(secondSupervisor.id());

        edit(leader, id, ProjectJson.request(ProjectType.THESIS, unit, ProjectJson.ru("No sup"),
                        ", \"version\": " + version(id)))
                .andExpect(status().isOk());
        assertThat(linkedSupervisors(id)).isEmpty();
    }

    @Test
    void fr14_supervisorWhoLostTheRoleStaysWhenKeptByIdAndKeepsTheStoredName() throws Exception {
        TestUser leader = fixtures.user(Role.STUDENT);
        TestUser formerSupervisor = fixtures.user(Role.STUDENT);
        TestUser otherStudent = fixtures.user(Role.STUDENT);
        long unit = fixtures.facultyUnit();
        long id = ledProject(leader, ProjectType.THESIS, ProjectStatus.IDEA, Visibility.INTERNAL);
        fixtures.member(id, formerSupervisor.id(), "Stored Supervisor Name", MemberRole.SUPERVISOR);

        edit(leader, id, ProjectJson.request(ProjectType.THESIS, unit, ProjectJson.ru("Kept"),
                        ", \"version\": " + version(id) + ", \"supervisorId\": " + formerSupervisor.id()))
                .andExpect(status().isOk());
        assertThat(linkedSupervisors(id)).containsExactly(formerSupervisor.id());
        assertThat(memberNames(id)).containsExactlyInAnyOrder("Leader " + leader.id(), "Stored Supervisor Name");

        edit(leader, id, ProjectJson.request(ProjectType.THESIS, unit, ProjectJson.ru("Not a supervisor"),
                        ", \"version\": " + version(id) + ", \"supervisorId\": " + otherStudent.id()))
                .andExpect(status().isBadRequest());
    }

    @Test
    void fr14_translationsTagsAndAttachmentsAreReplacedByTheRequest() throws Exception {
        TestUser leader = fixtures.user(Role.STUDENT);
        long unit = fixtures.facultyUnit();
        long oldTag = fixtures.tag(TagKind.DOMAIN);
        long newTag = fixtures.tag(TagKind.TECHNOLOGY);
        long id = ledProject(leader, ProjectType.THESIS, ProjectStatus.IDEA, Visibility.INTERNAL);
        fixtures.tagged(id, oldTag);
        fixtures.attachment(id, AttachmentKind.DEMO, "https://example.org/old", false);

        edit(leader, id, ProjectJson.request(ProjectType.THESIS, unit,
                        "{\"en\": {\"title\": \"New\", \"abstract\": \"Text\"}}",
                        ", \"version\": " + version(id) + ", \"tagIds\": [" + newTag + "],"
                                + " \"attachments\": [{\"kind\": \"GITHUB\", \"url\": \"https://github.com/example/new\","
                                + " \"internal\": false}]"))
                .andExpect(status().isOk());

        mvc.perform(get("/api/projects/{id}", id).with(as(leader)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.translations.ru").doesNotExist())
                .andExpect(jsonPath("$.translations.en.title").value("New"))
                .andExpect(jsonPath("$.tags.length()").value(1))
                .andExpect(jsonPath("$.tags[0].id").value(newTag))
                .andExpect(jsonPath("$.attachments.length()").value(1))
                .andExpect(jsonPath("$.attachments[0].kind").value("GITHUB"));
    }

    @Test
    void fr17_successfulEditWritesOneLogEntryAndUpdatesUpdatedAt() throws Exception {
        TestUser leader = fixtures.user(Role.STUDENT);
        long unit = fixtures.facultyUnit();
        long id = ledProject(leader, ProjectType.THESIS, ProjectStatus.IDEA, Visibility.INTERNAL);
        Object updatedBefore = core(id).get(3);

        edit(leader, id, ProjectJson.request(ProjectType.THESIS, unit, ProjectJson.ru("Logged"),
                        ", \"version\": " + version(id)))
                .andExpect(status().isOk());

        assertThat(auditCount(id, "PROJECT_EDITED")).isEqualTo(1);
        assertThat(core(id).get(3)).isNotEqualTo(updatedBefore);
    }

    private ResultActions edit(TestUser account, long id, String json) throws Exception {
        return mvc.perform(put("/api/projects/{id}", id)
                .with(csrf())
                .with(as(account))
                .contentType(MediaType.APPLICATION_JSON)
                .content(json));
    }

    private long ledProject(TestUser leader, ProjectType type, ProjectStatus status, Visibility visibility) {
        long id = fixtures.project(leader, type, status, visibility);
        fixtures.member(id, leader.id(), "Leader " + leader.id(), MemberRole.LEADER);
        fixtures.translation(id, "ru", "Old", "Old abstract");
        return id;
    }

    private long version(long id) {
        return jdbc.sql("SELECT version FROM project WHERE id = :id").param("id", id).query(Long.class).single();
    }

    private int auditCount(long id, String action) {
        return jdbc.sql("SELECT count(*) FROM audit_log WHERE entity_type = 'PROJECT' AND entity_id = :id AND action = :action")
                .param("id", id)
                .param("action", action)
                .query(Integer.class)
                .single();
    }

    private List<Object> core(long id) {
        return jdbc.sql("SELECT source, created_by, created_at, updated_at FROM project WHERE id = :id")
                .param("id", id)
                .query((rs, row) -> List.<Object>of(rs.getString("source"), rs.getLong("created_by"),
                        rs.getTimestamp("created_at"), rs.getTimestamp("updated_at")))
                .single();
    }

    private Object consentAt(long id) {
        return jdbc.sql("SELECT public_consent_at FROM project WHERE id = :id")
                .param("id", id)
                .query((rs, row) -> rs.getObject("public_consent_at"))
                .list()
                .get(0);
    }

    private String visibility(long id) {
        return jdbc.sql("SELECT visibility FROM project WHERE id = :id").param("id", id).query(String.class).single();
    }

    private List<String> memberNames(long id) {
        return jdbc.sql("SELECT full_name FROM project_member WHERE project_id = :id")
                .param("id", id)
                .query(String.class)
                .list();
    }

    private List<Long> linkedSupervisors(long id) {
        return jdbc.sql("SELECT user_id FROM project_member WHERE project_id = :id AND role = 'SUPERVISOR' AND user_id IS NOT NULL")
                .param("id", id)
                .query(Long.class)
                .list();
    }

    private static RequestPostProcessor as(TestUser account) {
        if (account == null) {
            return request -> request;
        }
        return user(account.email());
    }

    @Test
    void fr14_editKeepsTheStoredInactiveUnitButCannotMoveToAnotherInactiveOne() throws Exception {
        TestUser leader = fixtures.user(Role.STUDENT);
        long faculty = fixtures.facultyUnit();
        long center = fixtures.centerUnit();
        long id = ledProject(leader, ProjectType.THESIS, ProjectStatus.IDEA, Visibility.INTERNAL);
        setActive(false, faculty, center);
        try {
            edit(leader, id, ProjectJson.request(ProjectType.THESIS, faculty, ProjectJson.ru("Kept unit"),
                            ", \"version\": " + version(id)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.unitName.en").exists());
            edit(leader, id, ProjectJson.request(ProjectType.THESIS, center, ProjectJson.ru("Moved unit"),
                            ", \"version\": " + version(id)))
                    .andExpect(status().isBadRequest());
        } finally {
            setActive(true, faculty, center);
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
