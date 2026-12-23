package com.mealbridge.controller;

import com.mealbridge.model.Donation;
import com.mealbridge.model.DonationStatus;
import com.mealbridge.model.RequestStatus;
import com.mealbridge.repo.DonationRepository;
import com.mealbridge.repo.NgoRequestRepository;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

/** Feature 5 - dashboard numbers (public, no personal data). */
@RestController
@RequestMapping("/api/stats")
public class StatsController {
    /** Assumption used only for the "waste reduced" estimate: roughly 0.4 kg of food per serving. */
    static final double KG_PER_MEAL = 0.4;

    private final DonationRepository donations;
    private final NgoRequestRepository requests;

    public StatsController(DonationRepository donations, NgoRequestRepository requests) {
        this.donations = donations;
        this.requests = requests;
    }

    @GetMapping
    public Map<String, Object> stats() {
        Map<String, Long> byStatus = new LinkedHashMap<>();
        for (DonationStatus s : DonationStatus.values()) byStatus.put(s.name(), 0L);

        long total = 0, meals = 0;
        for (Donation d : donations.findAll()) {
            total++;
            byStatus.merge(d.status.name(), 1L, Long::sum);
            if (d.status == DonationStatus.DELIVERED || d.status == DonationStatus.COMPLETED) meals += d.quantity;
        }
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("totalDonations", total);
        m.put("pendingRequests", requests.countByStatus(RequestStatus.PENDING));
        m.put("completedDeliveries", byStatus.get("DELIVERED") + byStatus.get("COMPLETED"));
        m.put("mealsSaved", meals);
        m.put("wasteReducedKg", Math.round(meals * KG_PER_MEAL * 10.0) / 10.0);
        m.put("byStatus", byStatus);
        return m;
    }
}
