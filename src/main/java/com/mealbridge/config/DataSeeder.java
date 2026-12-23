package com.mealbridge.config;

import com.mealbridge.model.Role;
import com.mealbridge.model.User;
import com.mealbridge.repo.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/** Creates the default Admin account the first time the app starts. */
@Component
public class DataSeeder implements CommandLineRunner {
    private final UserRepository users;
    private final PasswordEncoder encoder;

    @Value("${mealbridge.admin.email}") private String adminEmail;
    @Value("${mealbridge.admin.password}") private String adminPassword;

    public DataSeeder(UserRepository users, PasswordEncoder encoder) {
        this.users = users;
        this.encoder = encoder;
    }

    @Override
    public void run(String... args) {
        if (users.existsByEmailIgnoreCase(adminEmail)) return;
        User a = new User();
        a.name = "Administrator";
        a.email = adminEmail;
        a.password = encoder.encode(adminPassword);
        a.role = Role.ADMIN;
        users.save(a);
        System.out.println("Default admin created: " + adminEmail);
    }
}
