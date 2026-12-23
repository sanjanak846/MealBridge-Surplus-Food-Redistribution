package com.mealbridge.controller;

import com.mealbridge.model.Role;
import com.mealbridge.model.User;
import com.mealbridge.model.Volunteer;
import com.mealbridge.repo.UserRepository;
import com.mealbridge.repo.VolunteerRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;
import java.util.regex.Pattern;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private static final Pattern EMAIL = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");

    public record RegisterReq(String name, String email, String password, String role,
                              String phone, String address, Double latitude, Double longitude) {}
    public record LoginReq(String email, String password) {}
    public record LocationReq(Double latitude, Double longitude) {}

    private final UserRepository users;
    private final VolunteerRepository volunteers;
    private final PasswordEncoder encoder;
    private final AuthHelper auth;

    public AuthController(UserRepository users, VolunteerRepository volunteers,
                          PasswordEncoder encoder, AuthHelper auth) {
        this.users = users;
        this.volunteers = volunteers;
        this.encoder = encoder;
        this.auth = auth;
    }

    private static boolean blank(String s) {
        return s == null || s.isBlank();
    }

    @PostMapping("/register")
    @Transactional
    public User register(@RequestBody RegisterReq req, HttpSession session) {
        if (req == null || blank(req.name()) || blank(req.email()) || blank(req.password()) || blank(req.role())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Name, email, password and role are required.");
        }
        if (!EMAIL.matcher(req.email().trim()).matches()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Enter a valid email address.");
        }
        if (req.password().length() < 6) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Password must be at least 6 characters.");
        }
        Role role;
        try {
            role = Role.valueOf(req.role().trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid role.");
        }
        if (role == Role.ADMIN) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Admin accounts cannot be self-registered.");
        }
        if (users.existsByEmailIgnoreCase(req.email().trim())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This email is already registered.");
        }
        User u = new User();
        u.name = req.name().trim();
        u.email = req.email().trim().toLowerCase();
        u.password = encoder.encode(req.password());
        u.role = role;
        u.phone = req.phone();
        u.address = req.address();
        u.latitude = req.latitude();
        u.longitude = req.longitude();
        users.save(u);

        if (role == Role.VOLUNTEER) {
            Volunteer v = new Volunteer();
            v.user = u;
            volunteers.save(v);
        }
        auth.login(session, u);
        return u;
    }

    @PostMapping("/login")
    public User login(@RequestBody LoginReq req, HttpServletRequest request) {
        if (req == null || blank(req.email()) || blank(req.password())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Email and password are required.");
        }
        User u = users.findByEmailIgnoreCase(req.email().trim()).orElse(null);
        if (u == null || !encoder.matches(req.password(), u.password)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid email or password.");
        }
        if (!u.active) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "This account has been disabled by the admin.");
        }
        HttpSession old = request.getSession(false);
        if (old != null) old.invalidate();          // new session id after login (avoids session fixation)
        auth.login(request.getSession(true), u);
        return u;
    }

    @PostMapping("/logout")
    public Map<String, String> logout(HttpSession session) {
        session.invalidate();
        return Map.of("message", "Logged out.");
    }

    @GetMapping("/me")
    public User me(HttpSession session) {
        return auth.require(session, "Not logged in.");
    }

    /** Saves the browser-detected location (Geolocation API) on the user's profile. */
    @PutMapping("/location")
    public User updateLocation(@RequestBody LocationReq req, HttpSession session) {
        User u = auth.require(session, "Not logged in.");
        if (req == null || req.latitude() == null || req.longitude() == null
                || req.latitude() < -90 || req.latitude() > 90 || req.longitude() < -180 || req.longitude() > 180) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid location.");
        }
        u.latitude = req.latitude();
        u.longitude = req.longitude();
        return users.save(u);
    }
}
