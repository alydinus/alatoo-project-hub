package kg.alatoo.hub.auth;

import kg.alatoo.hub.PostgresTestConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Import(PostgresTestConfig.class)
class DevProfileAbsentTest {

    @Autowired
    private MockMvc mvc;

    @Test
    void fr3_devUsersIsNotFoundOutsideDevProfile() throws Exception {
        mvc.perform(get("/api/dev/users"))
                .andExpect(status().isNotFound());
    }

    @Test
    void fr3_devLoginIsNotFoundOutsideDevProfile() throws Exception {
        mvc.perform(post("/api/dev/login")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\": \"student@example.com\"}"))
                .andExpect(status().isNotFound());
    }
}
