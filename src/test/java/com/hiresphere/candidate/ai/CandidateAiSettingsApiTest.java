package com.hiresphere.candidate.ai;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class CandidateAiSettingsApiTest {

    @Value("${local.server.port}")
    private int port;

    private int status(String method, String body) throws Exception {
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/v1/candidates/me/ai-settings"))
                .header("Content-Type", "application/json");
        HttpRequest request = (body == null ? builder.GET() : builder.method(method, HttpRequest.BodyPublishers.ofString(body))).build();
        return HttpClient.newHttpClient().send(request, HttpResponse.BodyHandlers.discarding()).statusCode();
    }

    @Test
    void bothEndpointsShouldNeedALogin() throws Exception {
        assertThat(status("GET", null)).isEqualTo(401);
        assertThat(status("PUT", "{\"allowAiReview\":true}")).isEqualTo(401);
    }
}