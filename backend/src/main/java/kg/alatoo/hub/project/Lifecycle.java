package kg.alatoo.hub.project;

import kg.alatoo.hub.user.Role;

import java.util.List;
import java.util.Optional;

public final class Lifecycle {

    public enum Who {
        LEADER,
        LEADER_OR_RESPONSIBLE,
        RESPONSIBLE,
        INCUBATOR_MANAGER_OR_ADMIN
    }

    public record Transition(ProjectStatus from, ProjectStatus to, Who who, boolean commentRequired) {
    }

    public record Actor(boolean leader, boolean responsible, Role role) {
    }

    private static final List<Transition> TRANSITIONS = List.of(
            new Transition(ProjectStatus.IDEA, ProjectStatus.MODERATION, Who.LEADER, false),
            new Transition(ProjectStatus.MODERATION, ProjectStatus.RECRUITING, Who.RESPONSIBLE, false),
            new Transition(ProjectStatus.MODERATION, ProjectStatus.IDEA, Who.RESPONSIBLE, true),
            new Transition(ProjectStatus.RECRUITING, ProjectStatus.IN_PROGRESS, Who.LEADER_OR_RESPONSIBLE, false),
            new Transition(ProjectStatus.IN_PROGRESS, ProjectStatus.DEFENDED, Who.RESPONSIBLE, false),
            new Transition(ProjectStatus.DEFENDED, ProjectStatus.OPEN_FOR_CONTINUATION, Who.RESPONSIBLE, false),
            new Transition(ProjectStatus.DEFENDED, ProjectStatus.ARCHIVED, Who.RESPONSIBLE, false),
            new Transition(ProjectStatus.DEFENDED, ProjectStatus.STARTUP, Who.INCUBATOR_MANAGER_OR_ADMIN, false)
    );

    private Lifecycle() {
    }

    public static Optional<Transition> find(ProjectStatus from, ProjectStatus to) {
        return TRANSITIONS.stream()
                .filter(transition -> transition.from() == from && transition.to() == to)
                .findFirst();
    }

    public static List<ProjectStatus> targetsFor(ProjectStatus from, Actor actor) {
        return TRANSITIONS.stream()
                .filter(transition -> transition.from() == from && permits(transition, actor))
                .map(Transition::to)
                .toList();
    }

    public static boolean permits(Transition transition, Actor actor) {
        return switch (transition.who()) {
            case LEADER -> actor.leader();
            case LEADER_OR_RESPONSIBLE -> actor.leader() || actor.responsible();
            case RESPONSIBLE -> actor.responsible();
            case INCUBATOR_MANAGER_OR_ADMIN -> actor.role() == Role.INCUBATOR_MANAGER || actor.role() == Role.ADMIN;
        };
    }
}
