package com.mealbridge.controller;

import com.mealbridge.model.Role;
import com.mealbridge.model.User;
import com.mealbridge.repo.UserRepository;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.util.Arrays;

/** Session-based login check used by every controller. */
@Component
public class AuthHelper {
    public static final String SESSION_KEY = "uid";
    private final UserRepository users;

    public AuthHelper(UserRepository users) {
        this.users = users;
    }

    public User current(HttpSession session) {
        Object id = session.getAttribute(SESSION_KEY);
        if (!(id instanceof Long)) return null;
        return users.findById((Long) id).filter(u -> u.active).orElse(null);
    }

    public User require(HttpSession session, Role... roles) {
        String who = "user";
        if (roles.length == 1) {
            who = roles[0] == Role.NGO ? "NGO" : roles[0].name().charAt(0) + roles[0].name().substring(1).toLowerCase();
        }
        return require(session, "Please login as a " + who + " to continue.", roles);
    }

    public User require(HttpSession session, String message, Role... roles) {
        User u = current(session);
        if (u == null || (roles.length > 0 && !Arrays.asList(roles).contains(u.role))) {
            throw new ResponseStatusException(u == null ? HttpStatus.UNAUTHORIZED : HttpStatus.FORBIDDEN, message);
        }
        return u;
    }

    public void login(HttpSession session, User u) {
        session.setAttribute(SESSION_KEY, u.id);
    }
}
