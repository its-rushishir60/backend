package com.clienttrack.auth.service;

import com.clienttrack.auth.entity.Admin;
import com.clienttrack.auth.repository.AdminRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/** Creates the first admin from configuration. Does nothing once any admin exists. */
@Component
public class AdminInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminInitializer.class);

    private final AdminRepository admins;
    private final PasswordEncoder encoder;
    private final String name;
    private final String email;
    private final String password;

    public AdminInitializer(AdminRepository admins, PasswordEncoder encoder,
                            @Value("${app.admin.name}") String name,
                            @Value("${app.admin.email}") String email,
                            @Value("${app.admin.password}") String password) {
        this.admins = admins;
        this.encoder = encoder;
        this.name = name;
        this.email = email;
        this.password = password;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (admins.count() > 0) {
            return;
        }
        String problem = email.isBlank() ? "Admin email is missing" : PasswordRules.problem(password);
        if (problem != null) {
            log.warn("No admin account exists and none was created: {}. Set app.admin.email and "
                    + "app.admin.password (or ADMIN_EMAIL, ADMIN_PASSWORD) and restart.", problem);
            return;
        }
        Admin admin = new Admin();
        admin.setName(name);
        admin.setEmail(AuthService.normaliseEmail(email));
        admin.setPassword(encoder.encode(password));
        admins.save(admin);
        log.info("Created the initial admin account");
    }
}
