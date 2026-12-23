package com.mealbridge.config;

import com.mealbridge.ai.ExpiryRiskService;
import com.mealbridge.ai.MatchScoreService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

@Configuration
public class AppConfig implements WebMvcConfigurer {

    @Value("${mealbridge.upload-dir:uploads}")
    private String uploadDir;

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public ExpiryRiskService expiryRiskService() {
        return new ExpiryRiskService();
    }

    @Bean
    public MatchScoreService matchScoreService() {
        return new MatchScoreService();
    }

    /** Serve uploaded donation photos at /uploads/<file>. */
    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        try {
            Path dir = Path.of(uploadDir).toAbsolutePath();
            Files.createDirectories(dir);
            registry.addResourceHandler("/uploads/**").addResourceLocations(dir.toUri().toString());
        } catch (IOException e) {
            throw new IllegalStateException("Cannot create upload directory " + uploadDir, e);
        }
    }
}
