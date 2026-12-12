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
    @Bean
    CommandLineRunner bootstrapAdmin(UserRepo userRepo, PasswordEncoder passwordEncoder,
            @Value("${ADMIN_BOOTSTRAP_USERNAME:}") String username,
            @Value("${ADMIN_BOOTSTRAP_EMAIL:}") String email,
            @Value("${ADMIN_BOOTSTRAP_PASSWORD:}") String password) {
        return args -> {
            boolean allBlank = username.isBlank() && email.isBlank() && password.isBlank();
            if (allBlank) return;
            if (username.isBlank() || email.isBlank() || password.length() < 12) {
                throw new IllegalStateException("Set ADMIN_BOOTSTRAP_USERNAME, ADMIN_BOOTSTRAP_EMAIL, and a password of at least 12 characters.");
            }
            if (userRepo.findByUsername(username).isPresent()) return;
            User admin = new User();
            admin.setUsername(username);
            admin.setEmail(email);
            admin.setPassword(passwordEncoder.encode(password));
            admin.setRole("ADMIN");
            userRepo.save(admin);
        };
    }
}
