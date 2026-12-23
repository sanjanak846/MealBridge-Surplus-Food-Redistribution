package com.mealbridge.ai;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** AI feature #1 - tests that need no network or API key. */
class ImageCheckServiceTest {
    private final ImageCheckService service = new ImageCheckService();

    @Test void withoutApiKeyItFallsBackToManualEntry() {
        ImageCheckService.Result r = service.analyze(new byte[]{1, 2, 3}, "image/jpeg");
        assertFalse(r.aiUsed);
        assertTrue(r.note.contains("manually"));
    }
    @Test void parsesPlainJsonReply() throws Exception {
        ImageCheckService.Result r = service.parseAnswer(
                "{\"isFood\": true, \"foodName\": \"Vegetable biryani\", \"foodType\": \"COOKED_MEAL\", \"note\": \"Rice dish.\"}");
        assertTrue(r.aiUsed);
        assertTrue(r.isFood);
        assertEquals("Vegetable biryani", r.foodName);
        assertEquals("COOKED_MEAL", r.foodType);
    }
    @Test void parsesJsonInsideCodeFences() throws Exception {
        ImageCheckService.Result r = service.parseAnswer("```json\n{\"isFood\": false, \"foodType\": \"OTHER\"}\n```");
        assertTrue(r.aiUsed);
        assertFalse(r.isFood);
    }
    @Test void unreadableReplyIsHandledSafely() throws Exception {
        ImageCheckService.Result r = service.parseAnswer("Sorry, I can't tell.");
        assertFalse(r.aiUsed);
    }
}
