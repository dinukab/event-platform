package lk.eventora.backend.auth;

import lk.eventora.backend.users.Role;
import lk.eventora.backend.users.UserService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/** Creates the admin account on a developer machine (profile "dev") when ADMIN_PASSWORD is set. */
@Slf4j
@Component
@Profile("dev")
@RequiredArgsConstructor
class DevAdminSeeder implements ApplicationRunner {

    private final UserService userService;
    private final PasswordEncoder passwordEncoder;
    private final Environment environment;

    @Override
    public void run(ApplicationArguments args) {
        String email = environment.getProperty("ADMIN_EMAIL", "admin@eventora.local");
        String password = environment.getProperty("ADMIN_PASSWORD", "");
        if (password.isBlank() || userService.findByEmail(email).isPresent()) {
            return;
        }
        userService.create(email, null, passwordEncoder.encode(password), "Platform Admin", Role.ADMIN);
        log.info("Created dev admin account {}", email);
    }
}
