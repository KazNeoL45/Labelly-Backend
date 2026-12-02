package com.labelly.web;

import com.labelly.domain.Role;
import com.labelly.service.AuthService;
import com.labelly.web.Dtos.LoginRequest;
import com.labelly.web.Dtos.LoginResponse;
import com.labelly.web.Dtos.MeResponse;
import jakarta.validation.Valid;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService auth;

    public AuthController(AuthService auth) {
        this.auth = auth;
    }

    @PostMapping("/login")
    public LoginResponse login(@Valid @RequestBody LoginRequest request) {
        AuthService.LoginResult result = auth.login(request.username(), request.password());
        return new LoginResponse(
                result.token().value(),
                result.token().expiresInSeconds(),
                result.user().getUsername(),
                result.user().getRole());
    }

    @GetMapping("/me")
    public MeResponse me(Authentication authentication) {
        boolean admin = authentication.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"));
        return new MeResponse(authentication.getName(), admin ? Role.ADMIN : Role.OPERATOR);
    }
}
