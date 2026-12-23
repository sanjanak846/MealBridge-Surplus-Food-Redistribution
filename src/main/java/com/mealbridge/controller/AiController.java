package com.mealbridge.controller;

import com.mealbridge.ai.ExpiryRiskService;
import com.mealbridge.ai.ImageCheckService;
import com.mealbridge.model.FoodType;
import com.mealbridge.model.Role;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

/** Endpoints the donor form calls while filling in a donation. */
@RestController
@RequestMapping("/api/ai")
public class AiController {

    private final ImageCheckService imageCheck;
    private final ExpiryRiskService risk;
    private final AuthHelper auth;

    public AiController(ImageCheckService imageCheck, ExpiryRiskService risk, AuthHelper auth) {
        this.imageCheck = imageCheck;
        this.risk = risk;
        this.auth = auth;
    }

    /** Feature #1: photo -> suggested food name/type + "does this look like food?" */
    @PostMapping(value = "/analyze-image", consumes = "multipart/form-data")
    public ImageCheckService.Result analyze(@RequestParam("image") MultipartFile image, HttpSession session) {
        auth.require(session, Role.DONOR);
        if (image.isEmpty()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose an image first.");
        if (image.getSize() > 5L * 1024 * 1024) {
            throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE, "Image is too large (max 5 MB).");
        }
        try {
            return imageCheck.analyze(image.getBytes(), image.getContentType());
        } catch (IOException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Could not read the image.");
        }
    }

    /** Feature #3 preview for the donor form (no NGO known yet, so travel = handling time only). */
    @GetMapping("/risk")
    public Map<String, Object> riskPreview(@RequestParam String foodType, @RequestParam String expiryTime,
                                           HttpSession session) {
        auth.require(session, Role.DONOR);
        FoodType type = FoodType.parse(foodType);
        LocalDateTime expiry;
        try {
            expiry = LocalDateTime.parse(expiryTime);
        } catch (Exception e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid expiry date/time.");
        }
        ExpiryRiskService.Assessment a = risk.assess(type, LocalDateTime.now(), expiry, null);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("risk", a.risk);
        m.put("reason", a.reason);
        m.put("hoursLeft", Math.round(a.hoursLeft * 10.0) / 10.0);
        return m;
    }
}
