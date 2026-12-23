package com.mealbridge.controller;

import com.mealbridge.ai.ExpiryRiskService;
import com.mealbridge.ai.MatchScoreService;
import com.mealbridge.model.*;
import com.mealbridge.repo.DonationRepository;
import com.mealbridge.repo.NgoRequestRepository;
import com.mealbridge.util.GeoUtils;
import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.*;

@RestController
@RequestMapping("/api/donations")
public class DonationController {

    static final int MAX_QUANTITY = 10_000;
    private static final long MAX_IMAGE_BYTES = 5L * 1024 * 1024;
    private static final Map<String, String> IMAGE_EXT = Map.of(
            "image/jpeg", ".jpg", "image/png", ".png", "image/webp", ".webp", "image/gif", ".gif");

    private final DonationRepository donations;
    private final NgoRequestRepository requests;
    private final AuthHelper auth;
    private final ViewBuilder views;
    private final ExpiryRiskService riskService;
    private final MatchScoreService matchService;

    @Value("${mealbridge.upload-dir:uploads}")
    private String uploadDir;

    public DonationController(DonationRepository donations, NgoRequestRepository requests, AuthHelper auth,
                              ViewBuilder views, ExpiryRiskService riskService, MatchScoreService matchService) {
        this.donations = donations;
        this.requests = requests;
        this.auth = auth;
        this.views = views;
        this.riskService = riskService;
        this.matchService = matchService;
    }

    private static boolean blank(String s) {
        return s == null || s.isBlank();
    }

    private static ResponseStatusException bad(String msg) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, msg);
    }

    /** Validates the form fields and copies them into the donation. Messages are shown to the donor as-is. */
    private void validateAndFill(Donation d, String foodName, String quantity, String foodType,
                                 String expiryTime, String address) {
        if (blank(foodName) || blank(quantity) || blank(foodType) || blank(expiryTime) || blank(address)) {
            throw bad("All fields are required.");
        }
        if (foodName.trim().length() > 100) throw bad("Food name must be 100 characters or fewer.");
        if (address.trim().length() > 255) throw bad("Address must be 255 characters or fewer.");

        int q;
        try {
            q = Integer.parseInt(quantity.trim());
        } catch (NumberFormatException e) {
            throw bad("Quantity must be a whole number greater than 0.");
        }
        if (q <= 0) throw bad("Quantity must be a whole number greater than 0.");
        if (q > MAX_QUANTITY) throw bad("Quantity is unrealistic (maximum " + MAX_QUANTITY + ").");

        FoodType type = FoodType.parse(foodType);
        if (type == null) throw bad("Invalid food type.");

        LocalDateTime expiry;
        try {
            expiry = LocalDateTime.parse(expiryTime.trim());
        } catch (Exception e) {
            throw bad("Invalid expiry date/time.");
        }
        if (!expiry.isAfter(LocalDateTime.now())) throw bad("Expiry date/time must be in the future.");

        d.foodName = foodName.trim();
        d.quantity = q;
        d.foodType = type;
        d.expiryTime = expiry;
        d.address = address.trim();
        d.riskLevel = riskService.assess(type, LocalDateTime.now(), expiry, null).risk;
    }

    @PostMapping(consumes = "multipart/form-data")
    public Map<String, Object> create(
            @RequestParam(required = false) String foodName,
            @RequestParam(required = false) String quantity,
            @RequestParam(required = false) String foodType,
            @RequestParam(required = false) String expiryTime,
            @RequestParam(required = false) String address,
            @RequestParam(required = false) Double latitude,
            @RequestParam(required = false) Double longitude,
            @RequestParam(required = false) String aiNote,
            @RequestParam(value = "image", required = false) MultipartFile image,
            HttpSession session) {

        User donor = auth.require(session, "Please login as a Donor to post a donation.", Role.DONOR);

        Donation d = new Donation();
        validateAndFill(d, foodName, quantity, foodType, expiryTime, address);

        Double lat = latitude != null ? latitude : donor.latitude;
        Double lng = longitude != null ? longitude : donor.longitude;
        if (lat == null || lng == null || lat < -90 || lat > 90 || lng < -180 || lng > 180) {
            throw bad("Location is required. Click 'Use my location' or allow location access.");
        }
        d.donor = donor;
        d.latitude = lat;
        d.longitude = lng;
        d.status = DonationStatus.AVAILABLE;
        d.aiNote = blank(aiNote) ? null : (aiNote.length() > 250 ? aiNote.substring(0, 250) : aiNote);
        d.image = saveImage(image);

        return views.donation(donations.save(d));
    }

    private String saveImage(MultipartFile image) {
        if (image == null || image.isEmpty()) return null;
        String ext = IMAGE_EXT.get(image.getContentType() == null ? "" : image.getContentType().toLowerCase());
        if (ext == null) throw bad("Image must be JPG, PNG, WEBP or GIF.");
        if (image.getSize() > MAX_IMAGE_BYTES) throw bad("Image is too large (max 5 MB).");
        try {
            Path dir = Path.of(uploadDir).toAbsolutePath();
            Files.createDirectories(dir);
            String name = UUID.randomUUID() + ext;           // server-chosen name: no path tricks from the client
            Files.write(dir.resolve(name), image.getBytes());
            return "/uploads/" + name;
        } catch (IOException e) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Could not save the image.");
        }
    }

    public record UpdateReq(String foodName, String quantity, String foodType, String expiryTime, String address) {}

    @GetMapping("/mine")
    public List<Map<String, Object>> mine(HttpSession session) {
        User donor = auth.require(session, Role.DONOR);
        List<Map<String, Object>> out = new ArrayList<>();
        for (Donation d : donations.findByDonorIdOrderByCreatedAtDesc(donor.id)) out.add(views.donation(d));
        return out;
    }

    private Donation ownedAvailable(Long id, User donor) {
        Donation d = donations.findById(id).orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Donation not found."));
        if (!d.donor.id.equals(donor.id)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "This is not your donation.");
        }
        if (d.status != DonationStatus.AVAILABLE && d.status != DonationStatus.EXPIRED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Only donations that are not yet requested can be changed.");
        }
        return d;
    }

    @PutMapping("/{id}")
    public Map<String, Object> update(@PathVariable Long id, @RequestBody UpdateReq req, HttpSession session) {
        User donor = auth.require(session, Role.DONOR);
        Donation d = ownedAvailable(id, donor);
        validateAndFill(d, req.foodName(), req.quantity(), req.foodType(), req.expiryTime(), req.address());
        d.status = DonationStatus.AVAILABLE;       // a corrected, future expiry re-lists an expired donation
        return views.donation(donations.save(d));
    }

    @DeleteMapping("/{id}")
    @Transactional
    public Map<String, String> delete(@PathVariable Long id, HttpSession session) {
        User donor = auth.require(session, Role.DONOR);
        Donation d = ownedAvailable(id, donor);
        requests.deleteByDonationId(d.id);          // old rejected/cancelled requests reference it
        donations.delete(d);
        return Map.of("message", "Donation deleted.");
    }

    /**
     * NGO "Smart Nearby Food Finder" - combines location + AI features #2 and #3:
     * distance (Haversine), expiry risk and a 0-100 match score for each donation.
     * sort = score (default) | distance | expiry
     */
    @GetMapping("/nearby")
    public List<Map<String, Object>> nearby(@RequestParam(required = false) Double lat,
                                            @RequestParam(required = false) Double lng,
                                            @RequestParam(defaultValue = "50") double radiusKm,
                                            @RequestParam(defaultValue = "score") String sort,
                                            HttpSession session) {
        User ngo = auth.require(session, Role.NGO);
        Double myLat = lat != null ? lat : ngo.latitude;
        Double myLng = lng != null ? lng : ngo.longitude;
        if (myLat == null || myLng == null) {
            throw bad("Your location is needed. Allow location access in the browser.");
        }
        radiusKm = Math.max(1, Math.min(radiusKm, 500));

        // What size of donation does this NGO usually ask for? (used by the match score)
        double typical = requests.findByNgoIdOrderByRequestDateDesc(ngo.id).stream()
                .filter(r -> r.status != RequestStatus.REJECTED)
                .mapToInt(r -> r.donation.quantity).average().orElse(0);

        LocalDateTime now = LocalDateTime.now();
        List<Map<String, Object>> out = new ArrayList<>();
        for (Donation d : donations.findByStatusAndExpiryTimeAfter(DonationStatus.AVAILABLE, now)) {
            if (d.latitude == null || d.longitude == null) continue;
            double dist = GeoUtils.haversineKm(myLat, myLng, d.latitude, d.longitude);
            if (dist > radiusKm) continue;

            ExpiryRiskService.Assessment a = riskService.assess(d.foodType, now, d.expiryTime, dist);
            int score = matchService.score(dist, a.hoursLeft, a.travelHours, d.quantity, typical);

            Map<String, Object> m = views.donation(d);
            m.put("distanceKm", Math.round(dist * 10.0) / 10.0);
            m.put("hoursLeft", Math.round(a.hoursLeft * 10.0) / 10.0);
            m.put("risk", a.risk);
            m.put("riskReason", a.reason);
            m.put("matchScore", score);
            out.add(m);
        }

        Comparator<Map<String, Object>> cmp;
        switch (sort) {
            case "distance": cmp = Comparator.comparingDouble(m -> (Double) m.get("distanceKm")); break;
            case "expiry":   cmp = Comparator.comparingDouble(m -> (Double) m.get("hoursLeft")); break;
            default:         cmp = Comparator.comparingInt((Map<String, Object> m) -> (Integer) m.get("matchScore")).reversed();
        }
        out.sort(cmp);
        return out;
    }
}
