package com.mealbridge.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Base64;
import java.util.Set;

/**
 * AI feature #1 - Image-based food check.
 *
 * The donor uploads a photo; we send it to a vision model and ask for JSON:
 *   { isFood, foodName, foodType, note }
 * The form is auto-filled from the answer and a photo that does not look like food is flagged.
 *
 * If no API key is configured, or the call fails, we return aiUsed=false and the donor simply
 * fills the form by hand. A photo can NOT prove food is safe - the NGO still inspects at pickup.
 */
@Service
public class ImageCheckService {

    private static final Set<String> SUPPORTED = Set.of("image/jpeg", "image/png", "image/gif", "image/webp");

    private static final String PROMPT =
            "You are helping a food-donation app. Look at this photo. Reply with ONLY a JSON object, no other text:\n"
          + "{\"isFood\": true|false, \"foodName\": \"short name, e.g. Vegetable biryani\", "
          + "\"foodType\": one of \"COOKED_MEAL\",\"BAKERY\",\"PACKAGED\",\"FRUITS_VEGETABLES\",\"OTHER\", "
          + "\"note\": \"one short sentence on what is visible; never claim the food is safe to eat\"}";

    public static class Result {
        public boolean aiUsed;
        public Boolean isFood;      // null when unknown
        public String foodName;
        public String foodType;
        public String note;
    }

    private final ObjectMapper mapper = new ObjectMapper();
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();

    @Value("${mealbridge.ai.api-key:}")
    private String apiKey;
    @Value("${mealbridge.ai.provider:gemini}")
    private String provider;            // "gemini" (free key) or "anthropic" (paid key)
    @Value("${mealbridge.ai.model:gemini-2.5-flash}")
    private String model;
    @Value("${mealbridge.ai.url:https://api.anthropic.com/v1/messages}")
    private String url;

    public boolean isConfigured() {
        return apiKey != null && !apiKey.isBlank();
    }

    public Result analyze(byte[] image, String contentType) {
        Result r = new Result();
        if (!isConfigured()) {
            r.note = "AI image check is not configured on this server - please fill in the details manually.";
            return r;
        }
        if (contentType == null || !SUPPORTED.contains(contentType.toLowerCase())) {
            r.note = "Image type not supported for AI check (use JPG, PNG, WEBP or GIF).";
            return r;
        }
        try {
            String b64 = Base64.getEncoder().encodeToString(image);
            String mime = contentType.toLowerCase();
            boolean gemini = "gemini".equalsIgnoreCase(provider);

            HttpRequest req = gemini ? geminiRequest(b64, mime) : anthropicRequest(b64, mime);
            HttpResponse<String> resp = http.send(req, HttpResponse.BodyHandlers.ofString());
            if (resp.statusCode() != 200) {
                r.note = "AI check unavailable right now (HTTP " + resp.statusCode() + ") - please fill in the details manually.";
                return r;
            }
            JsonNode root = mapper.readTree(resp.body());
            String answer = gemini
                    ? root.path("candidates").path(0).path("content").path("parts").path(0).path("text").asText("")
                    : root.path("content").path(0).path("text").asText("");
            return parseAnswer(answer);
        } catch (Exception e) {
            r.note = "AI check failed - please fill in the details manually.";
            return r;
        }
    }

    /** Google Gemini (free tier with an AI Studio key). */
    private HttpRequest geminiRequest(String b64, String mime) throws Exception {
        ObjectNode body = mapper.createObjectNode();
        ArrayNode parts = body.putArray("contents").addObject().putArray("parts");
        parts.addObject().put("text", PROMPT);
        ObjectNode inline = parts.addObject().putObject("inline_data");
        inline.put("mime_type", mime);
        inline.put("data", b64);
        body.putObject("generationConfig").put("responseMimeType", "application/json");

        String endpoint = "https://generativelanguage.googleapis.com/v1beta/models/" + model + ":generateContent";
        return HttpRequest.newBuilder(URI.create(endpoint))
                .timeout(Duration.ofSeconds(30))
                .header("content-type", "application/json")
                .header("x-goog-api-key", apiKey)
                .POST(HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(body)))
                .build();
    }

    /** Anthropic Claude (paid API key). */
    private HttpRequest anthropicRequest(String b64, String mime) throws Exception {
        ObjectNode body = mapper.createObjectNode();
        body.put("model", model);
        body.put("max_tokens", 300);
        ObjectNode msg = body.putArray("messages").addObject();
        msg.put("role", "user");
        ArrayNode content = msg.putArray("content");
        ObjectNode img = content.addObject();
        img.put("type", "image");
        ObjectNode source = img.putObject("source");
        source.put("type", "base64");
        source.put("media_type", mime);
        source.put("data", b64);
        ObjectNode text = content.addObject();
        text.put("type", "text");
        text.put("text", PROMPT);

        return HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofSeconds(30))
                .header("content-type", "application/json")
                .header("x-api-key", apiKey)
                .header("anthropic-version", "2023-06-01")
                .POST(HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(body)))
                .build();
    }

    /** Pulls the JSON object out of the model's reply (tolerates ```json fences). Package-visible for tests. */
    Result parseAnswer(String answer) throws Exception {
        Result r = new Result();
        int start = answer.indexOf('{');
        int end = answer.lastIndexOf('}');
        if (start < 0 || end <= start) {
            r.note = "AI reply could not be read - please fill in the details manually.";
            return r;
        }
        JsonNode n = mapper.readTree(answer.substring(start, end + 1));
        r.aiUsed = true;
        r.isFood = n.has("isFood") ? n.get("isFood").asBoolean() : null;
        r.foodName = n.path("foodName").asText(null);
        r.foodType = n.path("foodType").asText(null);
        r.note = n.path("note").asText(null);
        return r;
    }
}