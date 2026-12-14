package kg.alatoo.hub.project;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;
import java.util.Map;

public record ProjectRequest(
        @NotNull ProjectType type,
        @NotNull Integer year,
        @NotNull Long unitId,
        Long programId,
        Visibility visibility,
        Boolean publicConsent,
        Long parentProjectId,
        Long supervisorId,
        @Valid Map<Lang, Translation> translations,
        List<Long> tagIds,
        @Valid List<@NotNull @Valid Attachment> attachments,
        @Valid List<@NotNull @Valid Member> members,
        ProjectStatus status,
        Long version
) {

    public record Translation(
            @NotBlank @Size(max = 300) String title,
            @NotBlank @Size(max = 5000) @JsonProperty("abstract") String abstractText
    ) {
    }

    public record Attachment(
            @NotNull AttachmentKind kind,
            @NotBlank @Pattern(regexp = "^https?://.*") String url,
            Boolean internal
    ) {
    }

    public record Member(@NotBlank String fullName, @NotNull MemberRole role) {
    }
}
