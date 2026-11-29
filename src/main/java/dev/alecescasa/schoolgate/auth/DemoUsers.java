package dev.alecescasa.schoolgate.auth;

import dev.alecescasa.schoolgate.school.SchoolRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/**
 * Demo profile only: creates an admin and a guard for the demo school at startup, if missing.
 * Done in Java rather than SQL so the passwords are hashed by the same PasswordEncoder the
 * login uses.
 */
@Component
@Profile("demo")
public class DemoUsers implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoUsers.class);
    private static final UUID DEMO_SCHOOL = UUID.fromString("11111111-1111-1111-1111-111111111111");

    private final AppUserRepository users;
    private final SchoolRepository schools;
    private final PasswordEncoder encoder;
    private final String adminPassword;
    private final String guardPassword;

    public DemoUsers(AppUserRepository users, SchoolRepository schools, PasswordEncoder encoder,
                     @Value("${demo.admin-password}") String adminPassword,
                     @Value("${demo.guard-password}") String guardPassword) {
        this.users = users;
        this.schools = schools;
        this.encoder = encoder;
        this.adminPassword = adminPassword;
        this.guardPassword = guardPassword;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        create("admin", adminPassword, Role.ADMIN);
        create("guard", guardPassword, Role.GUARD);
    }

    private void create(String username, String password, Role role) {
        if (users.existsByUsername(username)) {
            return;
        }
        users.save(new AppUser(schools.getReferenceById(DEMO_SCHOOL), username, encoder.encode(password), role));
        log.info("Demo user created: {} ({})", username, role);
    }
}
