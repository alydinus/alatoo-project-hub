package kg.alatoo.hub.project;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "tag")
public class Tag {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TagKind kind;

    @Column(nullable = false)
    private String name;

    protected Tag() {
    }

    public Long getId() {
        return id;
    }

    public TagKind getKind() {
        return kind;
    }

    public String getName() {
        return name;
    }
}
