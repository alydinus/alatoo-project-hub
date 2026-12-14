package kg.alatoo.hub.project;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

@Embeddable
public class ProjectTranslation {

    @Column(nullable = false)
    private String title;

    @Column(name = "abstract", nullable = false)
    private String abstractText;

    protected ProjectTranslation() {
    }

    public ProjectTranslation(String title, String abstractText) {
        this.title = title;
        this.abstractText = abstractText;
    }

    public String getTitle() {
        return title;
    }

    public String getAbstractText() {
        return abstractText;
    }
}
