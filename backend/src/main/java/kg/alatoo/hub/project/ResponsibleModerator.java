package kg.alatoo.hub.project;

import kg.alatoo.hub.user.Role;

public final class ResponsibleModerator {

    private ResponsibleModerator() {
    }

    public static boolean isFor(Role role, ProjectType type, ProjectStatus status) {
        boolean startupTrack = type == ProjectType.STARTUP
                || type == ProjectType.PARTNER_TASK
                || status == ProjectStatus.STARTUP;
        return switch (role) {
            case ADMIN -> true;
            case INCUBATOR_MANAGER -> startupTrack;
            case FACULTY_MODERATOR -> !startupTrack;
            default -> false;
        };
    }
}
