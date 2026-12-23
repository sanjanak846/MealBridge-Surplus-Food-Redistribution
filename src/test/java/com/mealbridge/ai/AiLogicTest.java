package com.mealbridge.ai;

import com.mealbridge.model.FoodType;
import com.mealbridge.model.RiskLevel;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

/** Unit tests for AI feature #2 (match score) and #3 (expiry risk). Run: ./mvnw test */
class AiLogicTest {
    private final ExpiryRiskService risk = new ExpiryRiskService();
    private final MatchScoreService match = new MatchScoreService();
    private final LocalDateTime now = LocalDateTime.of(2026, 10, 25, 12, 0);

    @Test void expiredFoodIsHighRisk() {
        assertEquals(RiskLevel.HIGH, risk.assess(FoodType.COOKED_MEAL, now, now.minusHours(1), 3.0).risk);
    }
    @Test void foodThatCannotArriveInTimeIsHighRisk() {
        assertEquals(RiskLevel.HIGH, risk.assess(FoodType.COOKED_MEAL, now, now.plusHours(1), 20.0).risk);
    }
    @Test void cookedFoodWithSmallMarginIsMediumRisk() {
        assertEquals(RiskLevel.MEDIUM, risk.assess(FoodType.COOKED_MEAL, now, now.plusMinutes(100), 3.0).risk);
    }
    @Test void cookedFoodWithPlentyOfTimeIsLowRisk() {
        assertEquals(RiskLevel.LOW, risk.assess(FoodType.COOKED_MEAL, now, now.plusHours(3), 3.0).risk);
    }
    @Test void packagedFoodNeedsMoreHeadroomThanCooked() {
        assertEquals(RiskLevel.MEDIUM, risk.assess(FoodType.PACKAGED, now, now.plusHours(5), 3.0).risk);
        assertEquals(RiskLevel.LOW, risk.assess(FoodType.PACKAGED, now, now.plusHours(48), 10.0).risk);
    }
    @Test void donorSideCheckWorksWithoutDistance() {
        assertEquals(RiskLevel.LOW, risk.assess(FoodType.COOKED_MEAL, now, now.plusHours(3), null).risk);
    }

    @Test void nearerDonationScoresHigher() {
        assertTrue(match.score(3, 5, 0.85, 30, 30) > match.score(45, 5, 2.25, 30, 30));
    }
    @Test void undeliverableFoodScoresZero() {
        assertEquals(0, match.score(10, 0.5, 1.08, 30, 30));
    }
    @Test void urgentButFeasibleBeatsRelaxed() {
        assertTrue(match.score(5, 2.5, 0.9, 30, 30) > match.score(5, 30, 0.9, 30, 30));
    }
    @Test void quantityCloseToNgoUsualScoresHigher() {
        assertTrue(match.score(5, 5, 0.9, 30, 30) > match.score(5, 5, 0.9, 500, 30));
    }
    @Test void scoreStaysInRange() {
        int s = match.score(0, 2, 0.75, 30, 30);
        assertTrue(s >= 0 && s <= 100);
    }
}
