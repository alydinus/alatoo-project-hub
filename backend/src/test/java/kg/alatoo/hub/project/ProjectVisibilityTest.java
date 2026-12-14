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
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Import(PostgresTestConfig.class)
class ProjectVisibilityTest {

    private enum Kind {GUEST, PARTNER, STUDENT, MEMBER, FACULTY_MODERATOR, INCUBATOR_MANAGER, ADMIN}

    private static final List<ProjectType> TYPES = List.of(ProjectType.THESIS, ProjectType.STARTUP);
    private static final List<ProjectStatus> STATUSES = List.of(
            ProjectStatus.IDEA, ProjectStatus.MODERATION, ProjectStatus.RECRUITING);
    private static final List<Visibility> VISIBILITIES = List.of(
            Visibility.PUBLIC, Visibility.INTERNAL, Visibility.HIDDEN);

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ProjectFixtures fixtures;

    @Test
    void fr4_fr5_fr6_fr7_visibilityMatrixForCatalogAndCard() throws Exception {
        TestUser leader = fixtures.user(Role.STUDENT);
        TestUser student = fixtures.user(Role.STUDENT);
        TestUser partner = fixtures.user(Role.PARTNER);
        TestUser faculty = fixtures.user(Role.FACULTY_MODERATOR);
        TestUser manager = fixtures.user(Role.INCUBATOR_MANAGER);
        TestUser admin = fixtures.user(Role.ADMIN);
        long tag = fixtures.tag(TagKind.DOMAIN);

        List<MatrixProject> projects = new ArrayList<>();
        for (ProjectType type : TYPES) {
            for (ProjectStatus status : STATUSES) {
                for (Visibility visibility : VISIBILITIES) {
                    long id = fixtures.project(leader, type, status, visibility);
                    fixtures.member(id, leader.id(), "Matrix Leader", MemberRole.LEADER);
                    fixtures.tagged(id, tag);
                    projects.add(new MatrixProject(id, type, status, visibility));
                }
            }
        }

        List<ViewerCase> viewers = List.of(
                new ViewerCase(Kind.GUEST, null),
                new ViewerCase(Kind.PARTNER, partner),
                new ViewerCase(Kind.STUDENT, student),
                new ViewerCase(Kind.MEMBER, leader),
                new ViewerCase(Kind.FACULTY_MODERATOR, faculty),
                new ViewerCase(Kind.INCUBATOR_MANAGER, manager),
                new ViewerCase(Kind.ADMIN, admin)
        );

        for (ViewerCase viewer : viewers) {
            Set<Long> expectedIds = new HashSet<>();
            for (MatrixProject project : projects) {
                if (expectedVisible(viewer.kind(), project.type(), project.status(), project.visibility())) {
                    expectedIds.add(project.id());
                }
            }

            MvcResult catalog = mvc.perform(get("/api/projects").param("tagId", String.valueOf(tag))
                            .with(as(viewer.user())))
                    .andExpect(status().isOk())
                    .andReturn();
            String catalogBody = catalog.getResponse().getContentAsString();
            Set<Long> actualIds = JsonPath.<List<Number>>read(catalogBody, "$.items[*].id").stream()
                    .map(Number::longValue)
                    .collect(Collectors.toSet());
            assertThat(actualIds).as("catalog for %s", viewer.kind()).isEqualTo(expectedIds);
            assertThat(catalogBody).as("catalog body must not expose '@'").doesNotContain("@");

            for (MatrixProject project : projects) {
                boolean visible = expectedVisible(viewer.kind(), project.type(), project.status(), project.visibility());
                mvc.perform(get("/api/projects/{id}", project.id()).with(as(viewer.user())))
                        .andExpect(status().is(visible ? 200 : 404));
            }
        }
    }

    @Test
    void fr7_invisibleProjectAnswersNotFoundLikeMissingOne() throws Exception {
        TestUser faculty = fixtures.user(Role.FACULTY_MODERATOR);
        long hidden = fixtures.project(faculty, ProjectType.THESIS, ProjectStatus.RECRUITING, Visibility.HIDDEN);

        mvc.perform(get("/api/projects/{id}", hidden)).andExpect(status().isNotFound());
        mvc.perform(get("/api/projects/{id}", Long.MAX_VALUE)).andExpect(status().isNotFound());
    }

    @Test
    void fr8_internalAttachmentsAreLeftOutForPartnersAndGuests() throws Exception {
        TestUser faculty = fixtures.user(Role.FACULTY_MODERATOR);
        TestUser partner = fixtures.user(Role.PARTNER);
        TestUser student = fixtures.user(Role.STUDENT);
        long id = fixtures.project(faculty, ProjectType.THESIS, ProjectStatus.RECRUITING, Visibility.PUBLIC);
        fixtures.attachment(id, AttachmentKind.GITHUB, "https://github.com/example/fr8-public", false);
        fixtures.attachment(id, AttachmentKind.THESIS_TEXT, "https://files.example.edu/fr8-thesis.pdf", true);

        mvc.perform(get("/api/projects/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.attachments.length()").value(1))
                .andExpect(jsonPath("$.attachments[0].kind").value("GITHUB"));
        mvc.perform(get("/api/projects/{id}", id).with(as(new ViewerCase(Kind.PARTNER, partner).user())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.attachments.length()").value(1));
        mvc.perform(get("/api/projects/{id}", id).with(as(student)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.attachments.length()").value(2));
    }

    @Test
    void fr9_responsesContainNoEmailsOrUserIds() throws Exception {
        TestUser faculty = fixtures.user(Role.FACULTY_MODERATOR);
        TestUser supervisor = fixtures.user(Role.SUPERVISOR);
        TestUser student = fixtures.user(Role.STUDENT);
        long tag = fixtures.tag(TagKind.TECHNOLOGY);
        long id = fixtures.project(faculty, ProjectType.THESIS, ProjectStatus.RECRUITING, Visibility.PUBLIC);
        fixtures.translation(id, "en", "Privacy check project", "Abstract of the privacy check");
        fixtures.member(id, student.id(), "Named Student", MemberRole.LEADER);
        fixtures.member(id, supervisor.id(), "Named Supervisor", MemberRole.SUPERVISOR);
        fixtures.tagged(id, tag);

        String card = mvc.perform(get("/api/projects/{id}", id).with(as(student)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String list = mvc.perform(get("/api/projects").param("tagId", String.valueOf(tag)).with(as(student)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        for (String body : List.of(card, list)) {
            assertThat(body).doesNotContain("@");
            assertThat(body).doesNotContain("\"email\"");
            assertThat(body).doesNotContain("\"userId\"");
            assertThat(body).doesNotContain("\"createdBy\"");
        }
    }

    private RequestPostProcessor as(TestUser account) {
        if (account == null) {
            return request -> request;
        }
        return user(account.email());
    }

    private record ViewerCase(Kind kind, TestUser user) {
    }

    private record MatrixProject(long id, ProjectType type, ProjectStatus status, Visibility visibility) {
    }

    private static boolean expectedVisible(Kind kind, ProjectType type, ProjectStatus status, Visibility visibility) {
        boolean published = status != ProjectStatus.IDEA && status != ProjectStatus.MODERATION;
        boolean university = kind != Kind.GUEST && kind != Kind.PARTNER;
        boolean member = kind == Kind.MEMBER;
        boolean startupTrack = type == ProjectType.STARTUP || type == ProjectType.PARTNER_TASK
                || status == ProjectStatus.STARTUP;
        boolean responsible = switch (kind) {
            case ADMIN -> true;
            case INCUBATOR_MANAGER -> startupTrack;
            case FACULTY_MODERATOR -> !startupTrack;
            default -> false;
        };
        boolean publicOrUniversityInternal = published
                && (visibility == Visibility.PUBLIC || (visibility == Visibility.INTERNAL && university));
        return member || responsible || publicOrUniversityInternal;
    }
}
