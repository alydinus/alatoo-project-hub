package kg.alatoo.hub.project;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.MapKeyColumn;
import jakarta.persistence.MapKeyEnumerated;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.Instant;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Entity
@Table(name = "project")
public class Project {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ProjectType type;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ProjectStatus status;

    @Column(nullable = false)
    private Integer year;

    @Column(name = "unit_id", nullable = false)
    private Long unitId;

    @Column(name = "program_id")
    private Long programId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Visibility visibility;

    @Column(name = "parent_project_id")
    private Long parentProjectId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ProjectSource source;

    @Column(name = "public_consent_at")
    private Instant publicConsentAt;

    @Column(name = "created_by", nullable = false)
    private Long createdBy;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    private Long version;

    @ElementCollection
    @CollectionTable(name = "project_translation", joinColumns = @JoinColumn(name = "project_id"))
    @MapKeyColumn(name = "lang")
    @MapKeyEnumerated(EnumType.STRING)
    private Map<Lang, ProjectTranslation> translations = new EnumMap<>(Lang.class);

    @ElementCollection
    @CollectionTable(name = "project_member", joinColumns = @JoinColumn(name = "project_id"))
    private List<ProjectMember> members = new ArrayList<>();

    @ElementCollection
    @CollectionTable(name = "attachment", joinColumns = @JoinColumn(name = "project_id"))
    private List<ProjectAttachment> attachments = new ArrayList<>();

    @ManyToMany
    @JoinTable(
            name = "project_tag",
            joinColumns = @JoinColumn(name = "project_id"),
            inverseJoinColumns = @JoinColumn(name = "tag_id")
    )
    private Set<Tag> tags = new HashSet<>();

    protected Project() {
    }

    public Project(
            ProjectType type,
            ProjectStatus status,
            int year,
            long unitId,
            Long programId,
            Visibility visibility,
            Long parentProjectId,
            ProjectSource source,
            Instant publicConsentAt,
            long createdBy,
            Instant now
    ) {
        this.type = type;
        this.status = status;
        this.year = year;
        this.unitId = unitId;
        this.programId = programId;
        this.visibility = visibility;
        this.parentProjectId = parentProjectId;
        this.source = source;
        this.publicConsentAt = publicConsentAt;
        this.createdBy = createdBy;
        this.createdAt = now;
        this.updatedAt = now;
    }

    public void changeDetails(
            ProjectType type,
            int year,
            long unitId,
            Long programId,
            Visibility visibility,
            Instant publicConsentAt,
            Instant now
    ) {
        this.type = type;
        this.year = year;
        this.unitId = unitId;
        this.programId = programId;
        this.visibility = visibility;
        this.publicConsentAt = publicConsentAt;
        this.updatedAt = now;
    }

    public void changeStatus(ProjectStatus status, Instant now) {
        this.status = status;
        this.updatedAt = now;
    }

    public void addTranslation(Lang lang, ProjectTranslation translation) {
        translations.put(lang, translation);
    }

    public void addMember(ProjectMember member) {
        members.add(member);
    }

    public void addAttachment(ProjectAttachment attachment) {
        attachments.add(attachment);
    }

    public void addTag(Tag tag) {
        tags.add(tag);
    }

    public Long getId() {
        return id;
    }

    public ProjectType getType() {
        return type;
    }

    public ProjectStatus getStatus() {
        return status;
    }

    public Integer getYear() {
        return year;
    }

    public Long getUnitId() {
        return unitId;
    }

    public Long getProgramId() {
        return programId;
    }

    public Visibility getVisibility() {
        return visibility;
    }

    public Long getParentProjectId() {
        return parentProjectId;
    }

    public ProjectSource getSource() {
        return source;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public Instant getPublicConsentAt() {
        return publicConsentAt;
    }

    public Long getVersion() {
        return version;
    }

    public Map<Lang, ProjectTranslation> getTranslations() {
        return translations;
    }

    public List<ProjectMember> getMembers() {
        return members;
    }

    public List<ProjectAttachment> getAttachments() {
        return attachments;
    }

    public Set<Tag> getTags() {
        return tags;
    }
}
