package com.lostFound.lostFound.configuration;

import com.lostFound.lostFound.Entity.User;
import com.lostFound.lostFound.repository.UserRepo;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;

@Configuration
public class AdminBootstrapRunner {
    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(AdminBootstrapRunner.class);
    @Bean
    CommandLineRunner bootstrapAdmin(UserRepo userRepo, PasswordEncoder passwordEncoder,
            @Value("${ADMIN_BOOTSTRAP_USERNAME:}") String username,
            @Value("${ADMIN_BOOTSTRAP_EMAIL:}") String email,
            @Value("${ADMIN_BOOTSTRAP_PASSWORD:}") String password) {
        return args -> {
            boolean allBlank = username.isBlank() && email.isBlank() && password.isBlank();
            if (allBlank) return;
            if (username.isBlank() || email.isBlank() || password.isBlank() || password.length() < 12) {
                log.error("Admin setup skipped. Set a username, unused email and password of at least 12 characters.");
                return;
            }
            var existing = userRepo.findByUsername(username);
            if (existing.isPresent()) {
                if (!"ADMIN".equals(existing.get().getRole())) {
                    log.error("Admin setup skipped. Username is already registered to a non-admin.");
                }
                return;
            }
            if (userRepo.findByEmail(email).isPresent()) {
                log.error("Admin setup skipped. Email is already registered.");
                return;
            }
            User admin = new User();
            admin.setUsername(username);
            admin.setEmail(email);
            admin.setPassword(passwordEncoder.encode(password));
            admin.setRole("ADMIN");
            userRepo.save(admin);
        };
    }
}
