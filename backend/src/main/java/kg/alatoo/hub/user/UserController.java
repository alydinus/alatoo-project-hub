package kg.alatoo.hub.user;

import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/users")
public class UserController {

    private final UserService users;

    public UserController(UserService users) {
        this.users = users;
    }

    @GetMapping
    public UserPage list(@RequestParam(required = false) String q, @RequestParam(defaultValue = "0") int page) {
        return users.list(q, page);
    }

    @PutMapping("/{id}/role")
    public UserView changeRole(@PathVariable long id, @Valid @RequestBody RoleChangeRequest body) {
        return users.changeRole(id, body.role());
    }
}
