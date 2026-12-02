package com.labelly.service;

import com.labelly.domain.AppUser;
import com.labelly.domain.Role;
import com.labelly.repo.AppUserRepository;
import com.labelly.web.ApiException;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserService {

    private final AppUserRepository users;
    private final PasswordEncoder encoder;

    public UserService(AppUserRepository users, PasswordEncoder encoder) {
        this.users = users;
        this.encoder = encoder;
    }

    @Transactional(readOnly = true)
    public List<AppUser> list() {
        return users.findAll();
    }

    @Transactional
    public AppUser create(String username, String password, Role role) {
        String trimmed = username.trim();
        if (users.existsByUsernameIgnoreCase(trimmed)) {
            throw new ApiException(HttpStatus.CONFLICT, "That username is already taken.");
        }
        return users.save(new AppUser(trimmed, encoder.encode(password), role));
    }

    @Transactional
    public AppUser setEnabled(long id, boolean enabled, String actingUsername) {
        AppUser user = users.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "User not found."));
        if (!enabled && user.getUsername().equalsIgnoreCase(actingUsername)) {
            throw new ApiException(HttpStatus.CONFLICT, "You cannot disable your own account.");
        }
        user.setEnabled(enabled);
        return user;
    }
}
