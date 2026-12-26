package com.hiresphere.rag.service;

import com.hiresphere.ai.config.AiProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class GeminiEmbeddingService {

    private static final int FALLBACK_DIM = 128;
    private static final String EMBED_MODEL = "gemini-embedding-001";

    private final AiProperties aiProperties;
    private final JsonMapper jsonMapper;
    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();

    public record EmbeddingResult(double[] vector, String modelName) {}

    public EmbeddingResult embed(String text) {
        String clean = text == null ? "" : text.trim();
        if (clean.length() > 4000) {
            clean = clean.substring(0, 4000);
        }

        if (aiProperties.enabled() && aiProperties.gemini().hasKey()) {
            try {
                double[] remote = callGeminiEmbedding(clean);
                if (remote != null && remote.length > 0) {
                    return new EmbeddingResult(remote, EMBED_MODEL);
                }
            } catch (Exception e) {
                log.warn("Gemini embedding fallback triggered: {}", e.getMessage());
            }
        }
        return new EmbeddingResult(localHashEmbedding(clean), "local-hash-128");
    }

    public String serialize(double[] vec) {
        StringBuilder sb = new StringBuilder(vec.length * 8);
        for (int i = 0; i < vec.length; i++) {
            if (i > 0) sb.append(',');
            sb.append(String.format(Locale.US, "%.5f", vec[i]));
        }
        return sb.toString();
    }

    public double[] deserialize(String csv) {
        if (csv == null || csv.isBlank()) return new double[0];
        String[] parts = csv.split(",");
        double[] out = new double[parts.length];
        for (int i = 0; i < parts.length; i++) {
            out[i] = Double.parseDouble(parts[i]);
        }
        return out;
    }

    public double cosineSimilarity(double[] a, double[] b) {
        if (a.length == 0 || a.length != b.length) return 0.0;
        double dot = 0.0;
        double normA = 0.0;
        double normB = 0.0;
        for (int i = 0; i < a.length; i++) {
            dot += a[i] * b[i];
            normA += a[i] * a[i];
            normB += b[i] * b[i];
        }
        if (normA == 0.0 || normB == 0.0) return 0.0;
        return dot / (Math.sqrt(normA) * Math.sqrt(normB));
    }

    private double[] callGeminiEmbedding(String text) throws Exception {
        String baseUrl = aiProperties.gemini().baseUrl();
        String apiKey = aiProperties.gemini().apiKey();
        String url = baseUrl + "/models/" + EMBED_MODEL + ":embedContent?key=" + apiKey;

        Map<String, Object> payload = Map.of(
                "content", Map.of("parts", List.of(Map.of("text", text)))
        );
        String body = jsonMapper.writeValueAsString(payload);

        HttpRequest req = HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofSeconds(15))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();

        HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
        if (resp.statusCode() < 200 || resp.statusCode() >= 300) {
            throw new IllegalStateException("Gemini embed HTTP " + resp.statusCode());
        }

        JsonNode values = jsonMapper.readTree(resp.body()).path("embedding").path("values");
        if (!values.isArray() || values.isEmpty()) {
            return null;
        }
        double[] vec = new double[values.size()];
        for (int i = 0; i < values.size(); i++) {
            vec[i] = values.get(i).asDouble();
        }
        return vec;
    }

    private static double[] localHashEmbedding(String text) {
        double[] vec = new double[FALLBACK_DIM];
        String[] tokens = text.toLowerCase(Locale.ROOT).split("[^a-z0-9+#.]+");
        for (String tok : tokens) {
            if (tok.length() < 2) continue;
            int idx = Math.floorMod(tok.hashCode(), FALLBACK_DIM);
            vec[idx] += 1.0;
        }
        double norm = 0.0;
        for (double v : vec) norm += v * v;
        if (norm > 0.0) {
            double inv = 1.0 / Math.sqrt(norm);
            for (int i = 0; i < vec.length; i++) vec[i] *= inv;
        }
        return vec;
    }
}
