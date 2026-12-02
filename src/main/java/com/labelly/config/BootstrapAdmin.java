package com.labelly.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import com.labelly.domain.AppUser;
import com.labelly.domain.Role;
import com.labelly.repo.AppUserRepository;

@Component
public class BootstrapAdmin implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(BootstrapAdmin.class);

    private final AppUserRepository users;
    private final PasswordEncoder encoder;
    private final AppProperties props;

    public BootstrapAdmin(AppUserRepository users, PasswordEncoder encoder, AppProperties props) {
        this.users = users;
        this.encoder = encoder;
        this.props = props;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (users.count() > 0) {
            return;
        }
        String password = props.admin().password();
        if (password == null || password.length() < 10) {
            throw new IllegalStateException("No users exist yet: set ADMIN_PASSWORD (at least 10 characters) for the first start");
        }
        users.save(new AppUser(props.admin().username(), encoder.encode(password), Role.ADMIN));
        log.info("Created initial administrator '{}'", props.admin().username());
    }
}
