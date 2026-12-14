package kg.alatoo.hub.project;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/projects")
public class ProjectController {

    private final ProjectService projects;

    public ProjectController(ProjectService projects) {
        this.projects = projects;
    }

    @GetMapping
    public ProjectViews.Catalog catalog(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) ProjectType type,
            @RequestParam(required = false) Integer year,
            @RequestParam(required = false) Long programId,
            @RequestParam(required = false) ProjectStatus status,
            @RequestParam(required = false) Long tagId,
            @RequestParam(required = false) String supervisor,
            @RequestParam(defaultValue = "false") boolean mine,
            @RequestParam(defaultValue = "0") int page
    ) {
        return projects.catalog(
                new ProjectSearch.Filter(q, type, year, programId, status, tagId, supervisor, mine),
                page
        );
    }

    @GetMapping("/{id}")
    public ProjectViews.Card card(@PathVariable long id) {
        return projects.card(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ProjectViews.Card create(@Valid @RequestBody ProjectRequest body) {
        return projects.create(body);
    }

    @PutMapping("/{id}")
    public ProjectViews.Card edit(@PathVariable long id, @Valid @RequestBody ProjectRequest body) {
        return projects.edit(id, body);
    }

    @PostMapping("/{id}/status")
    public ProjectViews.Card changeStatus(
            @PathVariable long id,
            @Valid @RequestBody StatusChangeRequest body
    ) {
        return projects.changeStatus(id, body);
    }
}
