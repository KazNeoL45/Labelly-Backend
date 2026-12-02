package com.labelly.service;

import com.labelly.domain.AppUser;
import com.labelly.repo.AppUserRepository;
import com.labelly.web.ApiException;
import java.util.Locale;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class AuthService {

    public record LoginResult(JwtService.Token token, AppUser user) {
    }

    private final AppUserRepository users;
    private final PasswordEncoder encoder;
    private final JwtService jwt;
    private final LoginAttemptService attempts;
    private final String dummyHash;

    public AuthService(AppUserRepository users, PasswordEncoder encoder, JwtService jwt, LoginAttemptService attempts) {
        this.users = users;
        this.encoder = encoder;
        this.jwt = jwt;
        this.attempts = attempts;
        this.dummyHash = encoder.encode("timing-equalisation-value");
    }

    public LoginResult login(String username, String password) {
        String key = username.trim().toLowerCase(Locale.ROOT);
        attempts.checkAllowed(key);
        AppUser user = users.findByUsernameIgnoreCase(username.trim()).filter(AppUser::isEnabled).orElse(null);
        boolean valid = encoder.matches(password, user == null ? dummyHash : user.getPasswordHash()) && user != null;
        if (!valid) {
            attempts.recordFailure(key);
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Invalid username or password.");
        }
        attempts.recordSuccess(key);
        return new LoginResult(jwt.issue(user), user);
    }
}
