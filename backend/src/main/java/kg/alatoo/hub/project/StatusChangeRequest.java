package kg.alatoo.hub.project;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record StatusChangeRequest(
        @NotNull ProjectStatus status,
        @Size(max = 1000) String comment,
        Long version
) {
}
