package com.rentHub.shared.config;

import com.rentHub.auth.entity.User;
import com.rentHub.auth.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.util.Locale;

/** Creates the first administrator from ADMIN_EMAIL / ADMIN_PASSWORD, because admins cannot self-register. */
@Slf4j
@Component
@RequiredArgsConstructor
public class AdminBootstrap implements ApplicationRunner {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @Value("${app.admin.email:}")
    private String email;

    @Value("${app.admin.password:}")
    private String password;

    @Override
    public void run(ApplicationArguments args) {
        if (email.isBlank() || userRepository.existsByEmailIgnoreCase(email.trim())) {
            return;
        }
        if (password.length() < 8) {
            log.warn("ADMIN_PASSWORD must have at least 8 characters. No administrator was created.");
            return;
        }
        userRepository.save(User.builder()
                .fullName("RentHub Admin")
                .email(email.trim().toLowerCase(Locale.ROOT))
                .passwordHash(passwordEncoder.encode(password))
                .role(User.Role.ADMIN)
                .verified(true)
                .build());
        log.info("Administrator account created from ADMIN_EMAIL");
    }
}
