package com.hiresphere.semantic.service;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.hiresphere.ai.config.AiProperties;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.List;
import java.util.Locale;
import java.util.Map;

@Slf4j
@Component
public class GeminiEmbeddingClient {

    private static final List<String> MODELS = List.of("gemini-embedding-001", "text-embedding-004");
    private static final int FALLBACK_DIMS = 128;

    private final AiProperties aiProperties;
    private final RestClient restClient;

    public GeminiEmbeddingClient(AiProperties aiProperties) {
        this.aiProperties = aiProperties;
        this.restClient = RestClient.builder().build();
    }

    public EmbeddingVector embed(String text) {
        String clean = text == null ? "" : text.trim();
        if (clean.isEmpty()) {
            return new EmbeddingVector("local-trigram", new float[FALLBACK_DIMS]);
        }

        if (aiProperties.enabled() && aiProperties.gemini().hasKey()) {
            String baseUrl = aiProperties.gemini().baseUrl();
            String apiKey = aiProperties.gemini().apiKey();

            for (String model : MODELS) {
                try {
                    String url = baseUrl + "/models/" + model + ":embedContent?key=" + apiKey;
                    Map<String, Object> body = Map.of(
                            "model", "models/" + model,
                            "content", Map.of("parts", List.of(Map.of("text", clean)))
                    );
                    EmbedResponse res = restClient.post()
                            .uri(url)
                            .contentType(MediaType.APPLICATION_JSON)
                            .body(body)
                            .retrieve()
                            .body(EmbedResponse.class);

                    if (res != null && res.embedding() != null && res.embedding().values() != null
                            && !res.embedding().values().isEmpty()) {
                        float[] vec = toNormalizedFloatArray(res.embedding().values());
                        return new EmbeddingVector(model, vec);
                    }
                } catch (Exception e) {
                    log.debug("Embedding model {} unavailable: {}", model, e.getMessage());
                }
            }
        }

        return new EmbeddingVector("local-trigram", fallbackTrigramVector(clean));
    }

    public static double cosineSimilarity(float[] a, float[] b) {
        if (a == null || b == null || a.length != b.length || a.length == 0) {
            return 0.0;
        }
        double dot = 0.0;
        for (int i = 0; i < a.length; i++) {
            dot += (double) a[i] * b[i];
        }
        return Math.max(0.0, Math.min(1.0, dot));
    }

    public static String serialize(float[] vec) {
        StringBuilder sb = new StringBuilder(vec.length * 8);
        for (int i = 0; i < vec.length; i++) {
            if (i > 0) sb.append(',');
            sb.append(vec[i]);
        }
        return sb.toString();
    }

    public static float[] deserialize(String csv) {
        if (csv == null || csv.isBlank()) return new float[0];
        String[] parts = csv.split(",");
        float[] vec = new float[parts.length];
        for (int i = 0; i < parts.length; i++) {
            vec[i] = Float.parseFloat(parts[i]);
        }
        return vec;
    }

    private static float[] toNormalizedFloatArray(List<Double> values) {
        float[] arr = new float[values.size()];
        double normSq = 0.0;
        for (int i = 0; i < values.size(); i++) {
            float v = values.get(i).floatValue();
            arr[i] = v;
            normSq += (double) v * v;
        }
        return normalize(arr, normSq);
    }

    private static float[] fallbackTrigramVector(String text) {
        float[] vec = new float[FALLBACK_DIMS];
        String norm = " " + text.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9+#.\\s]", " ")
                .replaceAll("\\s+", " ").trim() + " ";
        for (int i = 0; i <= norm.length() - 3; i++) {
            int h = Math.abs(norm.substring(i, i + 3).hashCode()) % FALLBACK_DIMS;
            vec[h] += 1.0f;
        }
        double normSq = 0.0;
        for (float v : vec) normSq += (double) v * v;
        return normalize(vec, normSq);
    }

    private static float[] normalize(float[] arr, double normSq) {
        if (normSq <= 0.0) return arr;
        float inv = (float) (1.0 / Math.sqrt(normSq));
        for (int i = 0; i < arr.length; i++) {
            arr[i] *= inv;
        }
        return arr;
    }

    public record EmbeddingVector(String modelName, float[] values) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record EmbedResponse(EmbeddingValues embedding) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record EmbeddingValues(List<Double> values) {
    }
}