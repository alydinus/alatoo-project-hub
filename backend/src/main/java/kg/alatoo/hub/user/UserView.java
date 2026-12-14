package kg.alatoo.hub.user;

public record UserView(Long id, String name, String email, Role role) {

    public static UserView from(AppUser user) {
        return new UserView(user.getId(), user.getFullName(), user.getEmail(), user.getRole());
    }
}
