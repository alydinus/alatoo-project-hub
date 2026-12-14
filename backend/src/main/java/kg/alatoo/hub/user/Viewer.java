package kg.alatoo.hub.user;

public record Viewer(long userId, Role role) {

    public static final Viewer GUEST = new Viewer(-1L, null);

    public String roleName() {
        return role == null ? "GUEST" : role.name();
    }

    public boolean isUniversityUser() {
        return role != null && role != Role.PARTNER;
    }
}
