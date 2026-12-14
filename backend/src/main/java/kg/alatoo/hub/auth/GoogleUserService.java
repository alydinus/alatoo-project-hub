package kg.alatoo.hub.auth;

import kg.alatoo.hub.user.AppUser;
import kg.alatoo.hub.user.AppUserRepository;
import kg.alatoo.hub.user.Role;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserRequest;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserService;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Locale;

@Service
public class GoogleUserService extends OidcUserService {

    private static final String UNIVERSITY_DOMAIN = "alatoo.edu.kg";

    private final AppUserRepository users;

    public GoogleUserService(AppUserRepository users) {
        this.users = users;
    }

    @Override
    public OidcUser loadUser(OidcUserRequest userRequest) throws OAuth2AuthenticationException {
        OidcUser oidcUser = super.loadUser(userRequest);
        Object emailVerified = oidcUser.getClaims().get("email_verified");
        Object hostedDomain = oidcUser.getClaims().get("hd");
        admitOrCreate(
                oidcUser.getEmail(),
                Boolean.TRUE.equals(emailVerified),
                hostedDomain instanceof String domain ? domain : null,
                oidcUser.getFullName()
        );
        return new DefaultOidcUser(oidcUser.getAuthorities(), oidcUser.getIdToken(), oidcUser.getUserInfo(), "email");
    }

    public AppUser admitOrCreate(String email, boolean emailVerified, String hostedDomain, String fullName) {
        if (email == null
                || !emailVerified
                || !UNIVERSITY_DOMAIN.equals(hostedDomain)
                || !UNIVERSITY_DOMAIN.equalsIgnoreCase(emailDomain(email))
                || fullName == null
                || fullName.isBlank()) {
            throw new OAuth2AuthenticationException(
                    new OAuth2Error("access_denied", "Only verified @alatoo.edu.kg accounts can sign in", null));
        }
        String normalized = email.toLowerCase(Locale.ROOT);
        users.insertIfAbsent(normalized, fullName, Role.STUDENT.name(), Instant.now());
        return users.findByEmail(normalized).orElseThrow();
    }

    private static String emailDomain(String email) {
        return email.substring(email.lastIndexOf('@') + 1);
    }
}
