package kg.alatoo.hub.project;

import kg.alatoo.hub.PostgresTestConfig;
import kg.alatoo.hub.project.ProjectFixtures.TestUser;
import kg.alatoo.hub.user.Role;
import kg.alatoo.hub.user.Viewer;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@Import(PostgresTestConfig.class)
class ResponsibleModeratorAgreementTest {

    @Autowired
    private ProjectFixtures fixtures;

    @Autowired
    private ProjectSearch search;

    @Test
    void fr6_sqlVisibilityAgreesWithResponsibleModeratorForEveryRoleTypeAndStatus() {
        TestUser owner = fixtures.user(Role.STUDENT);
        for (Role role : Role.values()) {
            TestUser account = fixtures.user(role);
            Viewer viewer = new Viewer(account.id(), role);
            for (ProjectType type : ProjectType.values()) {
                for (ProjectStatus status : ProjectStatus.values()) {
                    long id = fixtures.insert(new ProjectFixtures.Spec(
                            owner.id(), type, status, Visibility.HIDDEN, 2026, null, Instant.now()));

                    assertThat(search.isVisible(id, viewer))
                            .as("role %s, type %s, status %s", role, type, status)
                            .isEqualTo(ResponsibleModerator.isFor(role, type, status));
                }
            }
        }
    }

    @Test
    void fr6_responsibleModeratorFollowsTheSpecDefinition() {
        assertThat(ResponsibleModerator.isFor(Role.FACULTY_MODERATOR, ProjectType.THESIS, ProjectStatus.RECRUITING)).isTrue();
        assertThat(ResponsibleModerator.isFor(Role.INCUBATOR_MANAGER, ProjectType.THESIS, ProjectStatus.RECRUITING)).isFalse();
        assertThat(ResponsibleModerator.isFor(Role.INCUBATOR_MANAGER, ProjectType.THESIS, ProjectStatus.STARTUP)).isTrue();
        assertThat(ResponsibleModerator.isFor(Role.FACULTY_MODERATOR, ProjectType.PARTNER_TASK, ProjectStatus.IDEA)).isFalse();
        assertThat(ResponsibleModerator.isFor(Role.ADMIN, ProjectType.RESEARCH, ProjectStatus.ARCHIVED)).isTrue();
    }
}
