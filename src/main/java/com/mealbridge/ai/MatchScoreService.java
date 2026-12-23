package com.mealbridge.ai;

/**
 * AI feature #2 - Smart NGO matching score (weighted scoring, 0-100).
 *
 *   score = 100 * ( 0.5 * closeness + 0.3 * urgency + 0.2 * quantityFit )
 *
 *   closeness   = 1 - distance / MAX_RADIUS_KM            (nearer is better)
 *   urgency     = 1 - slackHours / 12  (clamped 0..1)      (food that would soonest go to waste,
 *                                                            but can still be delivered, ranks higher)
 *   quantityFit = 1 - |quantity - typical| / max(...)      (close to what this NGO usually requests)
 *
 * slackHours = hoursLeft - travelHours. If slack <= 0 the food cannot be delivered in time -> score 0.
 * The weights are explainable and can be tuned in the report/viva.
 */
public class MatchScoreService {

    public static final double MAX_RADIUS_KM = 50.0;
    public static final double W_CLOSE = 0.5, W_URGENT = 0.3, W_QTY = 0.2;
    public static final double URGENCY_WINDOW_HOURS = 12.0;
    public static final double DEFAULT_TYPICAL_QTY = 30.0;

    private static double clamp01(double v) {
        return Math.max(0.0, Math.min(1.0, v));
    }

    /**
     * @param typicalQty average quantity this NGO usually requests; pass <= 0 if unknown
     * @return integer score 0..100
     */
    public int score(double distanceKm, double hoursLeft, double travelHours, int quantity, double typicalQty) {
        double slack = hoursLeft - travelHours;
        if (slack <= 0) return 0;

        double closeness = clamp01(1.0 - distanceKm / MAX_RADIUS_KM);
        double urgency = clamp01(1.0 - slack / URGENCY_WINDOW_HOURS);
        double typical = typicalQty > 0 ? typicalQty : DEFAULT_TYPICAL_QTY;
        double biggest = Math.max(quantity, typical);
        double quantityFit = biggest <= 0 ? 0.5 : clamp01(1.0 - Math.abs(quantity - typical) / biggest);

        double total = W_CLOSE * closeness + W_URGENT * urgency + W_QTY * quantityFit;
        return (int) Math.round(100.0 * total);
    }
}
