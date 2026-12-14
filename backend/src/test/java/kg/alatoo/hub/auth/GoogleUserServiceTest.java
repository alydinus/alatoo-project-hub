package kg.alatoo.hub.auth;

import kg.alatoo.hub.PostgresTestConfig;
import kg.alatoo.hub.user.AppUser;
import kg.alatoo.hub.user.Role;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Import(PostgresTestConfig.class)
class GoogleUserServiceTest {

    @Autowired
    private GoogleUserService googleUserService;

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void fr1_rejectsUnverifiedEmail() {
        assertThatThrownBy(() -> googleUserService.admitOrCreate(
                "unverified-1@alatoo.edu.kg", false, "alatoo.edu.kg", "Name"))
                .isInstanceOf(OAuth2AuthenticationException.class);
    }

    @Test
    void fr1_rejectsMissingHostedDomain() {
        assertThatThrownBy(() -> googleUserService.admitOrCreate(
                "nohd-1@alatoo.edu.kg", true, null, "Name"))
                .isInstanceOf(OAuth2AuthenticationException.class);
    }

    @Test
    void fr1_rejectsOtherHostedDomain() {
        assertThatThrownBy(() -> googleUserService.admitOrCreate(
                "otherhd-1@alatoo.edu.kg", true, "gmail.com", "Name"))
                .isInstanceOf(OAuth2AuthenticationException.class);
    }

    @Test
    void fr1_rejectsEmailWithUniversityDomainAsPrefix() {
        assertThatThrownBy(() -> googleUserService.admitOrCreate(
                "x@alatoo.edu.kg.evil.com", true, "alatoo.edu.kg", "Name"))
                .isInstanceOf(OAuth2AuthenticationException.class);
    }

    @Test
    void fr1_rejectsMissingName() {
        assertThatThrownBy(() -> googleUserService.admitOrCreate(
                "noname-1@alatoo.edu.kg", true, "alatoo.edu.kg", null))
                .isInstanceOf(OAuth2AuthenticationException.class);
    }

    @Test
    void fr1_rejectsBlankName() {
        assertThatThrownBy(() -> googleUserService.admitOrCreate(
                "blankname-1@alatoo.edu.kg", true, "alatoo.edu.kg", "   "))
                .isInstanceOf(OAuth2AuthenticationException.class);
    }

    @Test
    void fr1_acceptsVerifiedUniversityAccount() {
        AppUser user = googleUserService.admitOrCreate(
                "Accepted-1@Alatoo.edu.kg", true, "alatoo.edu.kg", "Accepted Student");

        assertThat(user.getEmail()).isEqualTo("accepted-1@alatoo.edu.kg");
        assertThat(user.getRole()).isEqualTo(Role.STUDENT);
    }

    @Test
    void fr2_firstSignInCreatesStudent() {
        AppUser user = googleUserService.admitOrCreate(
                "first-2@alatoo.edu.kg", true, "alatoo.edu.kg", "First Student");

        assertThat(user.getId()).isNotNull();
        assertThat(user.getRole()).isEqualTo(Role.STUDENT);
    }

    @Test
    void fr2_laterSignInKeepsChangedRole() {
        googleUserService.admitOrCreate("later-2@alatoo.edu.kg", true, "alatoo.edu.kg", "Later");
        jdbc.update("UPDATE app_user SET role = 'FACULTY_MODERATOR' WHERE email = ?", "later-2@alatoo.edu.kg");

        AppUser again = googleUserService.admitOrCreate("later-2@alatoo.edu.kg", true, "alatoo.edu.kg", "Later");

        assertThat(again.getRole()).isEqualTo(Role.FACULTY_MODERATOR);
    }

    @Test
    void fr2_simultaneousFirstSignInsGetTheSameUser() throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            for (int attempt = 0; attempt < 5; attempt++) {
                String email = "race-" + attempt + "-2@alatoo.edu.kg";
                CountDownLatch start = new CountDownLatch(1);
                Future<AppUser> first = pool.submit(() -> {
                    start.await();
                    return googleUserService.admitOrCreate(email, true, "alatoo.edu.kg", "Race");
                });
                Future<AppUser> second = pool.submit(() -> {
                    start.await();
                    return googleUserService.admitOrCreate(email, true, "alatoo.edu.kg", "Race");
                });
                start.countDown();

                assertThat(first.get(30, TimeUnit.SECONDS).getId())
                        .isEqualTo(second.get(30, TimeUnit.SECONDS).getId());
                assertThat(jdbc.queryForObject(
                        "SELECT count(*) FROM app_user WHERE email = ?", Integer.class, email)).isEqualTo(1);
            }
        } finally {
            pool.shutdownNow();
        }
    }
}
