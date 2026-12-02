package com.labelly.web;

import com.labelly.domain.AppUser;
import com.labelly.service.UserService;
import com.labelly.web.Dtos.CreateUserRequest;
import com.labelly.web.Dtos.EnabledRequest;
import com.labelly.web.Dtos.UserView;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/users")
public class UserController {

    private final UserService users;

    public UserController(UserService users) {
        this.users = users;
    }

    @GetMapping
    public List<UserView> list() {
        return users.list().stream().map(UserController::toView).toList();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public UserView create(@Valid @RequestBody CreateUserRequest request) {
        return toView(users.create(request.username(), request.password(), request.role()));
    }

    @PutMapping("/{id}/enabled")
    public UserView setEnabled(
            @PathVariable long id,
            @RequestBody EnabledRequest request,
            Authentication authentication) {
        return toView(users.setEnabled(id, request.enabled(), authentication.getName()));
    }

    private static UserView toView(AppUser user) {
        return new UserView(user.getId(), user.getUsername(), user.getRole(), user.isEnabled());
    }
}
