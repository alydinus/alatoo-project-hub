package kg.alatoo.hub.user;

import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import java.util.Locale;
import java.util.Optional;

@Component
public class CurrentUser {

    private final AppUserRepository users;

    public CurrentUser(AppUserRepository users) {
        this.users = users;
    }

    public Optional<AppUser> get() {
        return signedInEmail().flatMap(users::findByEmail);
    }

    public Optional<Long> id() {
        return signedInEmail().flatMap(users::findIdByEmail);
    }

    public Viewer viewer() {
        return get().map(user -> new Viewer(user.getId(), user.getRole())).orElse(Viewer.GUEST);
    }

    private static Optional<String> signedInEmail() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null
                || !authentication.isAuthenticated()
                || authentication instanceof AnonymousAuthenticationToken) {
            return Optional.empty();
        }
        return Optional.of(authentication.getName().toLowerCase(Locale.ROOT));
    }
}
