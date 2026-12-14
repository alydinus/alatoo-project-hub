package kg.alatoo.hub.project;

import kg.alatoo.hub.PostgresTestConfig;
import kg.alatoo.hub.project.ProjectFixtures.TestUser;
import kg.alatoo.hub.user.Role;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Import(PostgresTestConfig.class)
class ProjectCardTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ProjectFixtures fixtures;

    @Test
    void fr14_cardExposesEditFlagsVersionSupervisorAndLinkedMembers() throws Exception {
        TestUser leader = fixtures.user(Role.STUDENT);
        TestUser supervisor = fixtures.user(Role.SUPERVISOR);
        long id = fixtures.project(leader, ProjectType.THESIS, ProjectStatus.RECRUITING, Visibility.PUBLIC);
        fixtures.member(id, leader.id(), "Linked Leader", MemberRole.LEADER);
        fixtures.member(id, supervisor.id(), "Linked Supervisor", MemberRole.SUPERVISOR);
        fixtures.member(id, null, "Plain Member", MemberRole.MEMBER);
        fixtures.attachment(id, AttachmentKind.GITHUB, "https://github.com/example/card", false);
        fixtures.attachment(id, AttachmentKind.THESIS_TEXT, "https://files.example.edu/card.pdf", true);

        String body = mvc.perform(get("/api/projects/{id}", id).with(as(leader)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.canEdit").value(true))
                .andExpect(jsonPath("$.version").value(0))
                .andExpect(jsonPath("$.updatedAt").exists())
                .andExpect(jsonPath("$.supervisorId").value(supervisor.id()))
                .andExpect(jsonPath("$.members[?(@.fullName == 'Linked Leader')].linked").value(true))
                .andExpect(jsonPath("$.members[?(@.fullName == 'Plain Member')].linked").value(false))
                .andExpect(jsonPath("$.attachments[?(@.kind == 'THESIS_TEXT')].internal").value(true))
                .andReturn().getResponse().getContentAsString();

        assertThat(body).doesNotContain("@").doesNotContain("\"userId\"");
    }

    @Test
    void fr9_guestCardShowsPublicAttachmentsOnlyAndNoEditRights() throws Exception {
        TestUser leader = fixtures.user(Role.STUDENT);
        long id = fixtures.project(leader, ProjectType.THESIS, ProjectStatus.RECRUITING, Visibility.PUBLIC);
        fixtures.member(id, leader.id(), "Linked Leader", MemberRole.LEADER);
        fixtures.attachment(id, AttachmentKind.GITHUB, "https://github.com/example/guest", false);
        fixtures.attachment(id, AttachmentKind.THESIS_TEXT, "https://files.example.edu/guest.pdf", true);

        String body = mvc.perform(get("/api/projects/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.attachments.length()").value(1))
                .andExpect(jsonPath("$.attachments[0].internal").value(false))
                .andExpect(jsonPath("$.canEdit").value(false))
                .andExpect(jsonPath("$.supervisorId").doesNotExist())
                .andReturn().getResponse().getContentAsString();

        assertThat(body).doesNotContain("@").doesNotContain("\"userId\"");
    }

    @Test
    void fr14_canEditMembersIsTrueOnlyForTheResponsibleModerator() throws Exception {
        TestUser leader = fixtures.user(Role.STUDENT);
        TestUser faculty = fixtures.user(Role.FACULTY_MODERATOR);
        long id = fixtures.project(leader, ProjectType.THESIS, ProjectStatus.RECRUITING, Visibility.PUBLIC);
        fixtures.member(id, leader.id(), "Linked Leader", MemberRole.LEADER);

        mvc.perform(get("/api/projects/{id}", id).with(as(faculty)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.canEditMembers").value(true));
        mvc.perform(get("/api/projects/{id}", id).with(as(leader)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.canEditMembers").value(false));
        mvc.perform(get("/api/projects/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.canEditMembers").value(false));
    }

    private RequestPostProcessor as(TestUser account) {
        return user(account.email());
    }
}
