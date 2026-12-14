package kg.alatoo.hub.user;

import com.jayway.jsonpath.JsonPath;
import kg.alatoo.hub.PostgresTestConfig;
import kg.alatoo.hub.project.ProjectFixtures.TestUser;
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
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.stream.IntStream;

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
class UserManagementTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JdbcClient jdbc;

    @Test
    void fr21_adminSeesEveryRoleAndFacultyModeratorOnlyStudentsAndSupervisors() throws Exception {
        String marker = marker();
        TestUser admin = insert(marker + " admin", Role.ADMIN);
        TestUser faculty = insert(marker + " faculty", Role.FACULTY_MODERATOR);
        insert(marker + " student", Role.STUDENT);
        insert(marker + " supervisor", Role.SUPERVISOR);
        insert(marker + " partner", Role.PARTNER);
        insert(marker + " manager", Role.INCUBATOR_MANAGER);

        String asAdmin = list(admin, marker);
        assertThat(JsonPath.<Integer>read(asAdmin, "$.total")).isEqualTo(6);

        String asFaculty = list(faculty, marker);
        assertThat(JsonPath.<Integer>read(asFaculty, "$.total")).isEqualTo(2);
        List<String> roles = JsonPath.read(asFaculty, "$.items[*].role");
        assertThat(roles).containsExactlyInAnyOrder("STUDENT", "SUPERVISOR");
    }

    @Test
    void fr21_searchMatchesNameOrEmailIgnoringCase() throws Exception {
        String marker = marker();
        TestUser admin = insert(marker + " admin", Role.ADMIN);
        TestUser target = insert(marker + " Zeta Ivanova", Role.STUDENT);

        assertThat(JsonPath.<List<Number>>read(list(admin, marker.toUpperCase() + " ZETA"), "$.items[*].id")
                .stream().map(Number::longValue).toList()).containsExactly(target.id());
        String emailPart = target.email().substring(0, target.email().indexOf('@'));
        assertThat(JsonPath.<List<Number>>read(list(admin, emailPart.toUpperCase()), "$.items[*].id")
                .stream().map(Number::longValue).toList()).containsExactly(target.id());
    }

    @Test
    void fr21_wildcardsAreOrdinaryCharacters() throws Exception {
        String marker = marker();
        TestUser admin = insert(marker + " admin", Role.ADMIN);
        TestUser target = insert(marker + " Bekova", Role.STUDENT);

        for (String q : List.of("%", "_", marker + "%", "ov%")) {
            List<Number> ids = JsonPath.read(list(admin, q), "$.items[*].id");
            assertThat(ids.stream().map(Number::longValue)).doesNotContain(target.id());
        }
    }

    @Test
    void fr21_pagesHoldTwentyItemsOrderedByNameThenId() throws Exception {
        String marker = marker();
        TestUser admin = insert(marker + " admin", Role.ADMIN);
        List<String> names = new ArrayList<>();
        IntStream.rangeClosed(1, 25).forEach(i -> {
            String name = String.format("%s Page %02d", marker, i);
            names.add(name);
            insert(name, Role.STUDENT);
        });

        String first = list(admin, marker, 0);
        assertThat(JsonPath.<Integer>read(first, "$.total")).isEqualTo(26);
        assertThat(JsonPath.<Integer>read(first, "$.size")).isEqualTo(20);
        List<String> firstNames = JsonPath.read(first, "$.items[*].name");
        assertThat(firstNames).hasSize(20);

        String second = list(admin, marker, 1);
        assertThat(JsonPath.<Integer>read(second, "$.page")).isEqualTo(1);
        List<String> secondNames = JsonPath.read(second, "$.items[*].name");
        assertThat(secondNames).hasSize(6);
        assertThat(firstNames).doesNotContainAnyElementsOf(secondNames);
        assertThat(names).hasSize(25);
    }

    @Test
    void fr21_negativePageIsBadRequest() throws Exception {
        TestUser admin = insert(marker() + " admin", Role.ADMIN);

        mvc.perform(get("/api/users").param("page", "-1").with(as(admin)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void fr21_otherSignedInRolesAndGuestsCannotListUsers() throws Exception {
        TestUser student = insert(marker() + " student", Role.STUDENT);
        TestUser partner = insert(marker() + " partner", Role.PARTNER);
        TestUser manager = insert(marker() + " manager", Role.INCUBATOR_MANAGER);

        for (TestUser account : List.of(student, partner, manager)) {
            mvc.perform(get("/api/users").with(as(account))).andExpect(status().isForbidden());
        }
        mvc.perform(get("/api/users")).andExpect(status().isUnauthorized());
    }

    @Test
    void fr21_adminAssignsAnyRoleAndWritesOneLogEntry() throws Exception {
        TestUser admin = insert(marker() + " admin", Role.ADMIN);
        TestUser target = insert(marker() + " student", Role.STUDENT);

        changeRole(admin, target, "SUPERVISOR")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("SUPERVISOR"));
        changeRole(admin, target, "PARTNER").andExpect(status().isOk());

        assertThat(roleChangeComments(target.id())).containsExactly("STUDENT -> SUPERVISOR", "SUPERVISOR -> PARTNER");
    }

    @Test
    void fr21_facultyModeratorSwitchesOnlyStudentsAndSupervisors() throws Exception {
        TestUser faculty = insert(marker() + " faculty", Role.FACULTY_MODERATOR);
        TestUser student = insert(marker() + " student", Role.STUDENT);
        TestUser supervisor = insert(marker() + " supervisor", Role.SUPERVISOR);
        TestUser partner = insert(marker() + " partner", Role.PARTNER);
        TestUser admin = insert(marker() + " admin", Role.ADMIN);

        changeRole(faculty, student, "SUPERVISOR").andExpect(status().isOk());
        changeRole(faculty, supervisor, "STUDENT").andExpect(status().isOk());
        changeRole(faculty, student, "PARTNER").andExpect(status().isForbidden());
        changeRole(faculty, student, "FACULTY_MODERATOR").andExpect(status().isForbidden());
        changeRole(faculty, partner, "STUDENT").andExpect(status().isForbidden());
        changeRole(faculty, admin, "STUDENT").andExpect(status().isForbidden());

        assertThat(roleOf(student.id())).isEqualTo("SUPERVISOR");
        assertThat(roleOf(partner.id())).isEqualTo("PARTNER");
        assertThat(roleOf(admin.id())).isEqualTo("ADMIN");
    }

    @Test
    void fr21_nobodyChangesTheirOwnRole() throws Exception {
        TestUser admin = insert(marker() + " admin", Role.ADMIN);
        TestUser faculty = insert(marker() + " faculty", Role.FACULTY_MODERATOR);

        changeRole(admin, admin, "STUDENT").andExpect(status().isForbidden());
        changeRole(faculty, faculty, "STUDENT").andExpect(status().isForbidden());
        assertThat(roleOf(admin.id())).isEqualTo("ADMIN");
    }

    @Test
    void fr21_mutualRoleChangesFinishWithoutDeadlockAndTheDemotedAdminIsRefused() throws Exception {
        TestUser first = insert(marker() + " first", Role.ADMIN);
        TestUser second = insert(marker() + " second", Role.ADMIN);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch start = new CountDownLatch(1);
        try {
            Future<Integer> firstCall = pool.submit(() -> {
                start.await();
                return changeRole(first, second, "STUDENT").andReturn().getResponse().getStatus();
            });
            Future<Integer> secondCall = pool.submit(() -> {
                start.await();
                return changeRole(second, first, "STUDENT").andReturn().getResponse().getStatus();
            });
            start.countDown();
            assertThat(List.of(firstCall.get(30, TimeUnit.SECONDS), secondCall.get(30, TimeUnit.SECONDS)))
                    .containsExactlyInAnyOrder(200, 403);
        } finally {
            pool.shutdownNow();
        }
        assertThat(List.of(roleOf(first.id()), roleOf(second.id()))).containsExactlyInAnyOrder("ADMIN", "STUDENT");
    }

    @Test
    void fr21_unknownUserIsNotFound() throws Exception {
        TestUser admin = insert(marker() + " admin", Role.ADMIN);

        mvc.perform(put("/api/users/{id}/role", 999_999_999L)
                        .with(csrf())
                        .with(as(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"role\": \"STUDENT\"}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void fr21_sameRoleChangesNothingAndWritesNoLogEntry() throws Exception {
        TestUser admin = insert(marker() + " admin", Role.ADMIN);
        TestUser target = insert(marker() + " student", Role.STUDENT);

        changeRole(admin, target, "STUDENT").andExpect(status().isOk());

        assertThat(roleChangeComments(target.id())).isEmpty();
    }

    @Test
    void fr21_studentsAndGuestsCannotChangeRoles() throws Exception {
        TestUser student = insert(marker() + " student", Role.STUDENT);
        TestUser target = insert(marker() + " other", Role.STUDENT);

        changeRole(student, target, "SUPERVISOR").andExpect(status().isForbidden());
        changeRole(null, target, "SUPERVISOR").andExpect(status().isUnauthorized());
        assertThat(roleOf(target.id())).isEqualTo("STUDENT");
    }

    private TestUser insert(String fullName, Role role) {
        String email = "rl-" + UUID.randomUUID() + "@alatoo.edu.kg";
        long id = jdbc.sql("INSERT INTO app_user (email, full_name, role, created_at) "
                        + "VALUES (:email, :name, :role, now()) RETURNING id")
                .param("email", email)
                .param("name", fullName)
                .param("role", role.name())
                .query(Long.class)
                .single();
        return new TestUser(id, email, role);
    }

    private static String marker() {
        return "mk" + UUID.randomUUID().toString().substring(0, 8);
    }

    private String list(TestUser account, String q) throws Exception {
        return list(account, q, 0);
    }

    private String list(TestUser account, String q, int page) throws Exception {
        return mvc.perform(get("/api/users").param("q", q).param("page", String.valueOf(page)).with(as(account)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
    }

    private ResultActions changeRole(TestUser actor, TestUser target, String role) throws Exception {
        return mvc.perform(put("/api/users/{id}/role", target.id())
                .with(csrf())
                .with(as(actor))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"role\": \"" + role + "\"}"));
    }

    private List<String> roleChangeComments(long id) {
        return jdbc.sql("SELECT comment FROM audit_log WHERE entity_type = 'USER' AND entity_id = :id "
                        + "AND action = 'ROLE_CHANGED' ORDER BY id")
                .param("id", id)
                .query(String.class)
                .list();
    }

    private String roleOf(long id) {
        return jdbc.sql("SELECT role FROM app_user WHERE id = :id").param("id", id).query(String.class).single();
    }

    private static RequestPostProcessor as(TestUser account) {
        if (account == null) {
            return request -> request;
        }
        return user(account.email());
    }
}
