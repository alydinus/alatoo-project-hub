package kg.alatoo.hub.project;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;

@Embeddable
public class ProjectAttachment {

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private AttachmentKind kind;

    @Column(nullable = false)
    private String url;

    @Column(nullable = false)
    private boolean internal;

    protected ProjectAttachment() {
    }

    public ProjectAttachment(AttachmentKind kind, String url, boolean internal) {
        this.kind = kind;
        this.url = url;
        this.internal = internal;
    }

    public AttachmentKind getKind() {
        return kind;
    }

    public String getUrl() {
        return url;
    }

    public boolean isInternal() {
        return internal;
    }
}
