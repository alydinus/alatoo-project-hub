package kg.alatoo.hub.user;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class MeController {

    private final CurrentUser currentUser;
    private final ObjectProvider<ClientRegistrationRepository> clientRegistrations;

    public MeController(
            CurrentUser currentUser,
            ObjectProvider<ClientRegistrationRepository> clientRegistrations
    ) {
        this.currentUser = currentUser;
        this.clientRegistrations = clientRegistrations;
    }

    @GetMapping("/api/me")
    public MeResponse me() {
        return new MeResponse(
                currentUser.get().map(UserView::from).orElse(null),
                clientRegistrations.getIfAvailable() != null
        );
    }

    public record MeResponse(UserView user, boolean googleSignIn) {
    }
}
