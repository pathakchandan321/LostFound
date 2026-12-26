package com.lostFound.lostFound.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import tools.jackson.databind.json.JsonMapper;
import java.net.URI;
import java.net.http.*;
import java.time.Duration;
import java.util.*;

@Service
public class GeminiChat {
    private final String key;
    private final URI endpoint;
    private final JsonMapper json = new JsonMapper();
    private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build();
    private long minute;
    private int calls;
    private static final String GUIDE = String.join("\n", Arrays.stream(ChatbotService.Topic.values())
        .map(t -> t.name()+": "+t.en).toList());

    public GeminiChat(@Value("${GEMINI_API_KEY:}") String key,
                      @Value("${GEMINI_MODEL:gemini-3.1-flash-lite}") String model) {
        this.key = key.strip();
        this.endpoint = URI.create("https://generativelanguage.googleapis.com/v1beta/models/"+model+":generateContent");
    }

    public boolean enabled() { return !key.isEmpty(); }

    private synchronized boolean reserve() {
        long now = System.currentTimeMillis()/60000;
        if (now != minute) { minute=now; calls=0; }
        return ++calls <= 10;
    }

    public Optional<String> answer(String question, ChatbotService.Topic topic) {
        if (!enabled() || !reserve()) return Optional.empty();
        try {
            String rules = """
                You are FindX campus support. Use only the facts below, in the user's language
                (English, Hindi or Hinglish). Reply in plain text under 70 words without URLs.
                Do not request personal information or credentials. You cannot access accounts,
                perform actions or see reports. For unrelated requests ask a FindX question.
                """ + GUIDE + "\nCurrent topic: " + topic;
            var payload = Map.of("system_instruction", Map.of("parts",List.of(Map.of("text", rules))),
                "contents", List.of(Map.of("role","user","parts",List.of(Map.of("text",question)))),
                "generationConfig", Map.of("maxOutputTokens", 512, "temperature", 0.2));
            var req = HttpRequest.newBuilder(endpoint).timeout(Duration.ofSeconds(8))
                .header("x-goog-api-key",key).header("Content-Type","application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(payload))).build();
            var res = client.send(req,HttpResponse.BodyHandlers.ofString());
            if (res.statusCode()!=200) return Optional.empty();
            var candidate=json.readTree(res.body()).at("/candidates/0");
            if (!"STOP".equals(candidate.path("finishReason").asString(""))) return Optional.empty();
            var text=candidate.at("/content/parts/0/text").asString("").strip();
            if (!text.isBlank() && text.length()<=900 && !text.contains("://")) return Optional.of(text);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        } catch (java.io.IOException | RuntimeException ignored) {
            // Never log the key, question or provider response.
        }
        return Optional.empty();
    }
}
