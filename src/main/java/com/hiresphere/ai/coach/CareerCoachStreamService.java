package com.hiresphere.ai.coach;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.hiresphere.ai.config.AiProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import tools.jackson.databind.json.JsonMapper;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

@Slf4j
@Service
@RequiredArgsConstructor
public class CareerCoachStreamService {

    private final CareerCoachService coachService;
    private final AiProperties aiProperties;
    private final JsonMapper jsonMapper;

    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record StreamPart(String text) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record StreamContent(List<StreamPart> parts) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record StreamCandidate(StreamContent content) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record StreamChunk(List<StreamCandidate> candidates) {}

    public SseEmitter streamChat(Long userId, String rawMessage) {
        // Load profile/history & save user message inside a transaction before going async
        CareerCoachService.PreparedTurn prepared = coachService.prepareAndSaveUserTurn(userId, rawMessage);

        SseEmitter emitter = new SseEmitter(60_000L);
        Thread.startVirtualThread(() -> streamFromGemini(userId, prepared, emitter));
        return emitter;
    }

    private void streamFromGemini(Long userId, CareerCoachService.PreparedTurn prepared, SseEmitter emitter) {
        StringBuilder fullReply = new StringBuilder();
        try {
            AiProperties.Gemini cfg = aiProperties.gemini();
            String url = cfg.baseUrl() + "/models/" + cfg.model() + ":streamGenerateContent?alt=sse";

            Map<String, Object> body = Map.of(
                    "systemInstruction", Map.of("parts", List.of(Map.of("text", prepared.systemPrompt()))),
                    "contents", List.of(Map.of("role", "user", "parts", List.of(Map.of("text", prepared.prompt())))),
                    "generationConfig", Map.of("maxOutputTokens", Math.max(cfg.maxOutputTokens(), 1024))
            );

            HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .timeout(Duration.ofSeconds(45))
                    .header("Content-Type", "application/json")
                    .header("x-goog-api-key", cfg.apiKey())
                    .POST(HttpRequest.BodyPublishers.ofString(jsonMapper.writeValueAsString(body)))
                    .build();

            HttpResponse<Stream<String>> res = httpClient.send(req, HttpResponse.BodyHandlers.ofLines());
            if (res.statusCode() >= 400) {
                throw new IllegalStateException("Gemini stream returned HTTP " + res.statusCode());
            }

            try (Stream<String> lines = res.body()) {
                lines.forEach(line -> {
                    if (!line.startsWith("data:")) return;
                    String payload = line.substring(5).trim();
                    if (payload.isEmpty() || "[DONE]".equals(payload)) return;

                    String chunk = extractText(payload);
                    if (chunk != null && !chunk.isEmpty()) {
                        fullReply.append(chunk);
                        sendSafe(emitter, "chunk", Map.of("text", chunk));
                    }
                });
            }

            String finalText = fullReply.toString().strip();
            if (finalText.isEmpty()) {
                finalText = "I couldn't generate a response right now. Please try again.";
            }
            CareerCoachService.MessageDto saved = coachService.saveAssistantReply(userId, finalText);
            sendSafe(emitter, "done", Map.of("assistantMessage", saved));
            emitter.complete();
        } catch (Exception ex) {
            log.warn("Career coach SSE stream failed for user {}: {}", userId, ex.getMessage());
            sendSafe(emitter, "error", Map.of("message", "Could not stream response. Please try again."));
            emitter.complete();
        }
    }

    private String extractText(String jsonPayload) {
        try {
            StreamChunk parsed = jsonMapper.readValue(jsonPayload, StreamChunk.class);
            if (parsed.candidates() == null || parsed.candidates().isEmpty()) return null;
            StreamContent content = parsed.candidates().getFirst().content();
            if (content == null || content.parts() == null || content.parts().isEmpty()) return null;
            return content.parts().getFirst().text();
        } catch (Exception ignored) {
            return null;
        }
    }

    private void sendSafe(SseEmitter emitter, String eventName, Object data) {
        try {
            emitter.send(SseEmitter.event().name(eventName).data(data));
        } catch (Exception ignored) {
            // Client disconnected mid-stream
        }
    }
}