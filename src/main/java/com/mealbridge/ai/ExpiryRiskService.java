package com.mealbridge.ai;

import com.mealbridge.model.FoodType;
import com.mealbridge.model.RiskLevel;

import java.time.Duration;
import java.time.LocalDateTime;

/**
 * AI feature #3 - Expiry risk prediction (rule-based).
 *
 * Question answered: "Will this food still be safe by the time a volunteer can deliver it?"
 *   hoursLeft = expiry - now
 *   travel    = distance / AVG_SPEED + HANDLING   (handling = admin assigns + volunteer reaches donor)
 *   margin    = hoursLeft - travel
 *   HIGH   : margin <= 0
 *   MEDIUM : margin below a food-type threshold (cooked food needs more headroom than packaged)
 *   LOW    : otherwise
 *
 * These are heuristics, not food-safety guarantees. The NGO must still check the food at pickup.
 */
public class ExpiryRiskService {

    public static final double AVG_SPEED_KMH = 30.0;
    public static final double HANDLING_HOURS = 0.75;

    public static class Assessment {
        public final RiskLevel risk;
        public final String reason;
        public final double hoursLeft;
        public final double travelHours;

        public Assessment(RiskLevel risk, String reason, double hoursLeft, double travelHours) {
            this.risk = risk;
            this.reason = reason;
            this.hoursLeft = hoursLeft;
            this.travelHours = travelHours;
        }
    }

    /** Headroom (hours) we want between delivery and expiry, by food type. */
    static double safeMarginHours(FoodType type) {
        if (type == null) return 3.0;
        switch (type) {
            case COOKED_MEAL:       return 1.0;   // spoils fastest -> small absolute window
            case BAKERY:            return 6.0;
            case PACKAGED:          return 6.0;
            case FRUITS_VEGETABLES: return 6.0;
            default:                return 3.0;
        }
    }

    public static double hoursBetween(LocalDateTime from, LocalDateTime to) {
        return Duration.between(from, to).toMinutes() / 60.0;
    }

    /** @param distanceKm distance donor -> NGO, or null when no NGO is known yet (donor-side check). */
    public Assessment assess(FoodType type, LocalDateTime now, LocalDateTime expiry, Double distanceKm) {
        double hoursLeft = hoursBetween(now, expiry);
        double travel = HANDLING_HOURS + (distanceKm == null ? 0.0 : distanceKm / AVG_SPEED_KMH);

        if (hoursLeft <= 0) {
            return new Assessment(RiskLevel.HIGH, "Already expired", hoursLeft, travel);
        }
        double margin = hoursLeft - travel;
        if (margin <= 0) {
            return new Assessment(RiskLevel.HIGH,
                    String.format("Needs about %.1f h to deliver but only %.1f h left", travel, hoursLeft),
                    hoursLeft, travel);
        }
        if (margin < safeMarginHours(type)) {
            return new Assessment(RiskLevel.MEDIUM,
                    String.format("Tight: only %.1f h spare after estimated delivery", margin),
                    hoursLeft, travel);
        }
        return new Assessment(RiskLevel.LOW,
                String.format("%.1f h spare after estimated delivery", margin), hoursLeft, travel);
    }
}
