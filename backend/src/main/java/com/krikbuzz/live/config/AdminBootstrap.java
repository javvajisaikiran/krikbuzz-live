package com.krikbuzz.live.config;

import com.krikbuzz.live.entity.User;
import com.krikbuzz.live.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
public class AdminBootstrap implements ApplicationRunner {
    private static final Logger log = LoggerFactory.getLogger(AdminBootstrap.class);
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final String email;
    private final String password;
    private final String name;

    public AdminBootstrap(
            UserRepository userRepository, PasswordEncoder passwordEncoder,
            @Value("${krikbuzz.admin.email:admin@krikbuzz.live}") String email,
            @Value("${krikbuzz.admin.password}") String password,
            @Value("${krikbuzz.admin.name:Krikbuzz Admin}") String name) {
        if (password == null || password.isBlank()) {
            throw new IllegalArgumentException("ADMIN_PASSWORD must be configured");
        }
        this.userRepository = userRepository; this.passwordEncoder = passwordEncoder;
        this.email = email.trim().toLowerCase(); this.password = password; this.name = name;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!userRepository.existsByEmailIgnoreCase(email)) {
            userRepository.save(new User(name, email, passwordEncoder.encode(password), "admin"));
            log.info("Seeded configured admin account: {}", email);
        }
    }
}
