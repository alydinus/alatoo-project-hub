package kg.alatoo.hub.auth;

import kg.alatoo.hub.PostgresTestConfig;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("dev")
@Import(PostgresTestConfig.class)
class DevLoginTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JdbcClient jdbc;

    @Test
    void fr3_devUsersListsSeededUsers() throws Exception {
        mvc.perform(get("/api/dev/users"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].email").value(Matchers.hasItems(
                        "student@example.com", "student2@example.com", "partner@example.com")));
    }

    @Test
    void fr1_demoUsersCannotBeClaimedThroughUniversityDomain() {
        long universityEmails = jdbc.sql("SELECT count(*) FROM app_user WHERE lower(email) LIKE '%@alatoo.edu.kg'")
                .query(Long.class)
                .single();

        assertThat(universityEmails).isZero();
    }

    @Test
    void fr3_devLoginSignsInSeededUserAndMeReturnsIt() throws Exception {
        MvcResult login = mvc.perform(post("/api/dev/login")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\": \"Student@example.com\"}"))
                .andExpect(status().isNoContent())
                .andReturn();

        mvc.perform(get("/api/me").session((MockHttpSession) login.getRequest().getSession()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.email").value("student@example.com"))
                .andExpect(jsonPath("$.user.role").value("STUDENT"));
    }

    @Test
    void fr3_devLoginUnknownEmailIsNotFound() throws Exception {
        mvc.perform(post("/api/dev/login")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\": \"nobody@alatoo.edu.kg\"}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void fr3_meReturnsNullUserForGuest() throws Exception {
        mvc.perform(get("/api/me"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user").doesNotExist());
    }

    @Test
    void nfr3_writeWithoutCsrfTokenIsForbidden() throws Exception {
        mvc.perform(post("/api/dev/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\": \"student@example.com\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void nfr3_anonymousWriteToProtectedPathIsUnauthorized() throws Exception {
        mvc.perform(post("/api/projects").with(csrf()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void nfr3_logoutEndsSession() throws Exception {
        MvcResult login = mvc.perform(post("/api/dev/login")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\": \"moderator@example.com\"}"))
                .andExpect(status().isNoContent())
                .andReturn();
        MockHttpSession session = (MockHttpSession) login.getRequest().getSession();

        mvc.perform(post("/api/logout").with(csrf()).session(session))
                .andExpect(status().isNoContent());

        assertThat(session.isInvalid()).isTrue();
        mvc.perform(get("/api/me"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user").doesNotExist());
    }
}
