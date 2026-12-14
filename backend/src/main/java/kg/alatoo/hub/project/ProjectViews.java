package kg.alatoo.hub.project;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.Instant;
import java.util.List;
import java.util.Map;

public final class ProjectViews {

    private ProjectViews() {
    }

    public record Catalog(List<Summary> items, long total, int page, int size) {
    }

    public record Summary(
            long id,
            ProjectType type,
            ProjectStatus status,
            int year,
            Visibility visibility,
            Long unitId,
            Long programId,
            Map<Lang, Translation> translations,
            List<Member> members,
            List<Tag> tags
    ) {
    }

    public record Card(
            long id,
            ProjectType type,
            ProjectStatus status,
            int year,
            Visibility visibility,
            Long unitId,
            Long programId,
            Map<Lang, String> unitName,
            String programName,
            Map<Lang, Translation> translations,
            List<CardMember> members,
            List<Tag> tags,
            ProjectSource source,
            List<Attachment> attachments,
            Instant createdAt,
            Long parentProjectId,
            Long supervisorId,
            long version,
            Instant updatedAt,
            boolean canEdit,
            boolean canEditMembers,
            boolean canMakePublic,
            List<ProjectStatus> allowedTransitions,
            String returnComment
    ) {
    }

    public record Translation(String title, @JsonProperty("abstract") String abstractText) {
    }

    public record Member(String fullName, MemberRole role) {
    }

    public record CardMember(String fullName, MemberRole role, boolean linked) {
    }

    public record Attachment(AttachmentKind kind, String url, boolean internal) {
    }

    public record Tag(long id, TagKind kind, String name) {
    }
}
