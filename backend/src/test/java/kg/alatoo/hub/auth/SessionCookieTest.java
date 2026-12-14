package kg.alatoo.hub.auth;

import kg.alatoo.hub.PostgresTestConfig;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("dev")
@Import(PostgresTestConfig.class)
class SessionCookieTest {

    @LocalServerPort
    private int port;

    @Test
    void nfr3_csrfCookieIsAcceptedAndSessionCookieIsHttpOnlyLax() throws IOException, InterruptedException {
        HttpClient client = HttpClient.newHttpClient();

        HttpResponse<Void> me = client.send(
                HttpRequest.newBuilder(uri("/api/me")).GET().build(),
                HttpResponse.BodyHandlers.discarding());
        String csrfSetCookie = findSetCookie(me.headers().allValues("Set-Cookie"), "XSRF-TOKEN")
                .orElseThrow(() -> new AssertionError("GET /api/me did not set an XSRF-TOKEN cookie"));
        String csrfToken = csrfSetCookie.substring("XSRF-TOKEN=".length()).split(";", 2)[0];

        HttpResponse<Void> login = client.send(
                HttpRequest.newBuilder(uri("/api/dev/login"))
                        .header("Content-Type", "application/json")
                        .header("Cookie", "XSRF-TOKEN=" + csrfToken)
                        .header("X-XSRF-TOKEN", csrfToken)
                        .POST(HttpRequest.BodyPublishers.ofString("{\"email\": \"student@example.com\"}"))
                        .build(),
                HttpResponse.BodyHandlers.discarding());

        assertThat(login.statusCode()).isEqualTo(204);
        String sessionCookie = findSetCookie(login.headers().allValues("Set-Cookie"), "JSESSIONID")
                .orElseThrow(() -> new AssertionError("login did not set a session cookie"));
        assertThat(sessionCookie).containsIgnoringCase("HttpOnly");
        assertThat(sessionCookie).containsIgnoringCase("SameSite=Lax");
    }

    private URI uri(String path) {
        return URI.create("http://localhost:" + port + path);
    }

    private static Optional<String> findSetCookie(List<String> setCookies, String name) {
        return setCookies.stream().filter(value -> value.startsWith(name + "=")).findFirst();
    }
}
