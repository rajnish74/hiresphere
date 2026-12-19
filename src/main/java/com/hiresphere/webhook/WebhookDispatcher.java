package com.hiresphere.webhook;

import com.hiresphere.common.exception.BadRequestException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import tools.jackson.databind.json.JsonMapper;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class WebhookDispatcher {

    // backoff delays between retries: 1m, 5m, 15m (total 4 attempts)
    private static final int[] RETRY_MINUTES = {1, 5, 15};

    private final WebhookEndpointRepository endpointRepo;
    private final WebhookDeliveryRepository deliveryRepo;
    private final WebhookSigner signer;
    private final JsonMapper jsonMapper;

    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .followRedirects(HttpClient.Redirect.NEVER)
            .build();

    @Async
    public void dispatch(Long companyId, WebhookEventType event, Map<String, Object> data) {
        List<WebhookEndpoint> targets = endpointRepo.findByCompanyIdAndActiveTrue(companyId);
        if (targets.isEmpty()) return;

        String payload = buildPayload(event, data);
        for (WebhookEndpoint endpoint : targets) {
            if (!endpoint.subscribesTo(event)) continue;

            WebhookDelivery delivery = new WebhookDelivery();
            delivery.setEndpointId(endpoint.getId());
            delivery.setCompanyId(companyId);
            delivery.setEventType(event.name());
            delivery.setPayload(payload);
            delivery = deliveryRepo.save(delivery);

            deliverNow(delivery, endpoint);
        }
    }

    public WebhookDelivery sendPing(WebhookEndpoint endpoint) {
        String payload = buildPayload(WebhookEventType.PING, Map.of(
                "message", "HireSphere webhook test event",
                "endpointId", endpoint.getId()
        ));

        WebhookDelivery delivery = new WebhookDelivery();
        delivery.setEndpointId(endpoint.getId());
        delivery.setCompanyId(endpoint.getCompanyId());
        delivery.setEventType(WebhookEventType.PING.name());
        delivery.setPayload(payload);
        delivery = deliveryRepo.save(delivery);

        return deliverNow(delivery, endpoint);
    }

    public WebhookDelivery retryNow(WebhookDelivery delivery, WebhookEndpoint endpoint) {
        return deliverNow(delivery, endpoint);
    }

    @Scheduled(fixedDelay = 30_000)
    public void processRetries() {
        List<WebhookDelivery> due = deliveryRepo
                .findTop25ByStatusAndNextRetryAtBeforeOrderByNextRetryAtAsc(
                        WebhookDelivery.Status.RETRYING, Instant.now());

        for (WebhookDelivery delivery : due) {
            endpointRepo.findById(delivery.getEndpointId())
                    .filter(WebhookEndpoint::isActive)
                    .ifPresentOrElse(
                            ep -> deliverNow(delivery, ep),
                            () -> {
                                delivery.setStatus(WebhookDelivery.Status.FAILED);
                                delivery.setErrorMessage("Endpoint disabled or deleted");
                                delivery.setNextRetryAt(null);
                                deliveryRepo.save(delivery);
                            });
        }
    }

    private WebhookDelivery deliverNow(WebhookDelivery delivery, WebhookEndpoint endpoint) {
        delivery.setAttemptCount(delivery.getAttemptCount() + 1);
        long nowSec = Instant.now().getEpochSecond();
        String signature = signer.sign(endpoint.getSigningSecret(), nowSec, delivery.getPayload());

        URI targetUri;
        try {
            targetUri = WebhookUrlValidator.validate(endpoint.getUrl());
        } catch (BadRequestException ssrfBlocked) {
            log.warn("Blocked unsafe webhook delivery {} to {}: {}",
                    delivery.getId(), endpoint.getUrl(), ssrfBlocked.getMessage());
            delivery.setStatus(WebhookDelivery.Status.FAILED);
            delivery.setErrorMessage("Blocked by SSRF policy: " + truncate(ssrfBlocked.getMessage(), 220));
            delivery.setNextRetryAt(null);
            return deliveryRepo.save(delivery);
        }

        try {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(targetUri)
                    .timeout(Duration.ofSeconds(8))
                    .header("Content-Type", "application/json")
                    .header("User-Agent", "HireSphere-Webhooks/1.0")
                    .header("X-HireSphere-Event", delivery.getEventType())
                    .header("X-HireSphere-Delivery", String.valueOf(delivery.getId()))
                    .header("X-HireSphere-Signature", signature)
                    .POST(HttpRequest.BodyPublishers.ofString(delivery.getPayload()))
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            delivery.setHttpStatus(response.statusCode());
            delivery.setResponseBody(truncate(response.body(), 500));

            if (response.statusCode() >= 200 && response.statusCode() < 300) {
                delivery.setStatus(WebhookDelivery.Status.SUCCESS);
                delivery.setDeliveredAt(Instant.now());
                delivery.setNextRetryAt(null);
                delivery.setErrorMessage(null);
            } else {
                scheduleRetryOrFail(delivery, "HTTP " + response.statusCode());
            }
        } catch (Exception ex) {
            log.debug("Webhook delivery {} failed: {}", delivery.getId(), ex.getMessage());
            scheduleRetryOrFail(delivery, truncate(ex.getMessage(), 280));
        }

        return deliveryRepo.save(delivery);
    }

    private void scheduleRetryOrFail(WebhookDelivery delivery, String reason) {
        delivery.setErrorMessage(reason);
        int retryIdx = delivery.getAttemptCount() - 1;
        if (retryIdx < RETRY_MINUTES.length) {
            delivery.setStatus(WebhookDelivery.Status.RETRYING);
            delivery.setNextRetryAt(Instant.now().plus(Duration.ofMinutes(RETRY_MINUTES[retryIdx])));
        } else {
            delivery.setStatus(WebhookDelivery.Status.FAILED);
            delivery.setNextRetryAt(null);
        }
    }

    private String buildPayload(WebhookEventType event, Map<String, Object> data) {
        Map<String, Object> envelope = new LinkedHashMap<>();
        envelope.put("event", event.name());
        envelope.put("timestamp", Instant.now().toString());
        envelope.put("data", data);
        return jsonMapper.writeValueAsString(envelope);
    }

    private String truncate(String text, int max) {
        if (text == null) return null;
        return text.length() <= max ? text : text.substring(0, max);
    }
}