package com.rentHub.shared.config;

import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;

import java.util.ArrayList;
import java.util.List;

/** Refuses to start the live server with settings that are only meant for development. */
@Slf4j
@Configuration
@Profile("prod")
public class ProductionCheck {

    private final Environment env;

    public ProductionCheck(Environment env) {
        this.env = env;
    }

    @PostConstruct
    void verify() {
        List<String> problems = new ArrayList<>();
        if (get("app.jwt.secret").startsWith("replace-with")) problems.add("JWT_SECRET is still the example value");
        if (get("spring.datasource.password").isBlank() || get("spring.datasource.password").equals("change-me")) {
            problems.add("DB_PASSWORD is not set");
        }
        if (!get("app.frontend.url").startsWith("https://")) problems.add("FRONTEND_URL must start with https://");
        if (get("app.cors.allowed-origins").contains("localhost") || get("app.cors.allowed-origins").contains("*")) {
            problems.add("ALLOWED_ORIGINS must list only the live web address");
        }
        if (Boolean.parseBoolean(get("app.seed.enabled"))) problems.add("SEED_DEMO_DATA must be false");
        if (!problems.isEmpty()) {
            throw new IllegalStateException("Unsafe production settings: " + String.join("; ", problems));
        }
        if (get("app.esewa.product-code").equals("EPAYTEST")) log.warn("eSewa is in test mode: no real money is moved");
        if (!get("app.khalti.secret-key").isBlank() && !get("app.khalti.base-url").startsWith("https://khalti.com/")) {
            log.warn("Khalti is in test mode: no real money is moved");
        }
        if (get("spring.mail.username").isBlank()) log.warn("Mail is not configured: password reset will not work");
    }

    private String get(String name) {
        return env.getProperty(name, "");
    }
}
