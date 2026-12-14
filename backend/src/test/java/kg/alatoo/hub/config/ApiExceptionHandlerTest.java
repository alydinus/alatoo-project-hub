package kg.alatoo.hub.config;

import kg.alatoo.hub.PostgresTestConfig;
import kg.alatoo.hub.project.ProjectFixtures;
import kg.alatoo.hub.project.ProjectFixtures.TestUser;
import kg.alatoo.hub.user.Role;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Import(PostgresTestConfig.class)
class ApiExceptionHandlerTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ProjectFixtures fixtures;

    @Test
    void nfr3_nulCharacterInJsonTextIsBadRequest() throws Exception {
        TestUser student = fixtures.user(Role.STUDENT);
        long unit = fixtures.facultyUnit();
        String json = "{\"type\": \"THESIS\", \"year\": 2026, \"unitId\": " + unit
                + ", \"translations\": {\"ru\": {\"title\": \"Тема\\u0000\", \"abstract\": \"Описание\"}}}";

        mvc.perform(post("/api/projects")
                        .with(csrf())
                        .with(user(student.email()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isBadRequest());
    }

    @Test
    void nfr3_nulCharacterInSearchParameterIsBadRequest() throws Exception {
        mvc.perform(get("/api/projects").param("q", "\u0000"))
                .andExpect(status().isBadRequest());
    }
}
