package com.hiresphere.webhook;

import com.hiresphere.common.dto.ApiResponse;
import com.hiresphere.common.exception.BadRequestException;
import com.hiresphere.common.exception.ResourceNotFoundException;
import com.hiresphere.recruiter.entity.Company;
import com.hiresphere.recruiter.repository.CompanyRepository;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.time.Instant;
import java.util.List;
import java.util.Set;

@Tag(name = "Webhooks", description = "Company outbound webhooks & delivery logs")
@RestController
@RequestMapping("/api/v1/recruiter/webhooks")
@PreAuthorize("hasRole('RECRUITER')")
@RequiredArgsConstructor
public class WebhookController {

    private final CompanyRepository companyRepo;
    private final WebhookEndpointRepository endpointRepo;
    private final WebhookDeliveryRepository deliveryRepo;
    private final WebhookSigner signer;
    private final WebhookDispatcher dispatcher;

    public record CreateEndpointRequest(
            @NotBlank String url,
            String description,
            @NotEmpty List<WebhookEventType> events) {}

    public record EndpointDto(
            Long id,
            String url,
            String description,
            Set<String> events,
            boolean active,
            String secretPreview,
            String signingSecret, // returned only once right after creation
            Instant createdAt) {

        static EndpointDto from(WebhookEndpoint e, boolean revealSecret) {
            String preview = e.getSigningSecret().substring(0, 10) + "••••";
            return new EndpointDto(
                    e.getId(), e.getUrl(), e.getDescription(), e.eventSet(),
                    e.isActive(), preview, revealSecret ? e.getSigningSecret() : null, e.getCreatedAt());
        }
    }

    @GetMapping
    public ApiResponse<List<EndpointDto>> list(@AuthenticationPrincipal Jwt jwt) {
        Long companyId = myCompanyId(jwt);
        List<EndpointDto> list = endpointRepo.findByCompanyIdOrderByCreatedAtDesc(companyId).stream()
                .map(e -> EndpointDto.from(e, false))
                .toList();
        return ApiResponse.ok(list);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<EndpointDto> create(@AuthenticationPrincipal Jwt jwt,
                                           @Valid @RequestBody CreateEndpointRequest req) {
        Long companyId = myCompanyId(jwt);
        String cleanUrl = validateWebhookUrl(req.url());

        WebhookEndpoint ep = new WebhookEndpoint();
        ep.setCompanyId(companyId);
        ep.setUrl(cleanUrl);
        ep.setDescription(req.description() != null ? req.description().trim() : null);
        ep.setSigningSecret(signer.generateSecret());
        ep.setEvents(req.events().stream().map(Enum::name).distinct().reduce((a, b) -> a + "," + b).orElse(""));
        ep = endpointRepo.save(ep);

        return ApiResponse.ok("Webhook created. Copy the signing secret now.", EndpointDto.from(ep, true));
    }

    @PatchMapping("/{id}/toggle")
    public ApiResponse<EndpointDto> toggle(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        WebhookEndpoint ep = myEndpoint(jwt, id);
        ep.setActive(!ep.isActive());
        ep.setUpdatedAt(Instant.now());
        endpointRepo.save(ep);
        return ApiResponse.ok(ep.isActive() ? "Webhook resumed" : "Webhook paused", EndpointDto.from(ep, false));
    }

    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        endpointRepo.delete(myEndpoint(jwt, id));
        return ApiResponse.ok("Webhook deleted", null);
    }

    @PostMapping("/{id}/test")
    public ApiResponse<WebhookDelivery> sendTest(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        WebhookDelivery delivery = dispatcher.sendPing(myEndpoint(jwt, id));
        return ApiResponse.ok("Test event sent", delivery);
    }

    @GetMapping("/{id}/deliveries")
    public ApiResponse<List<WebhookDelivery>> deliveries(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        myEndpoint(jwt, id);
        return ApiResponse.ok(deliveryRepo.findTop25ByEndpointIdOrderByCreatedAtDesc(id));
    }

    @PostMapping("/deliveries/{deliveryId}/retry")
    public ApiResponse<WebhookDelivery> retry(@AuthenticationPrincipal Jwt jwt, @PathVariable Long deliveryId) {
        Long companyId = myCompanyId(jwt);
        WebhookDelivery delivery = deliveryRepo.findByIdAndCompanyId(deliveryId, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Delivery not found"));
        WebhookEndpoint ep = endpointRepo.findByIdAndCompanyId(delivery.getEndpointId(), companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Webhook endpoint not found"));
        return ApiResponse.ok("Delivery retried", dispatcher.retryNow(delivery, ep));
    }

    private Long myCompanyId(Jwt jwt) {
        Long userId = Long.valueOf(jwt.getSubject());
        Company company = companyRepo.findByOwnerId(userId)
                .orElseThrow(() -> new BadRequestException("Create a company profile before configuring webhooks"));
        return company.getId();
    }

    private WebhookEndpoint myEndpoint(Jwt jwt, Long id) {
        return endpointRepo.findByIdAndCompanyId(id, myCompanyId(jwt))
                .orElseThrow(() -> new ResourceNotFoundException("Webhook endpoint not found"));
    }

    // basic SSRF guard: block localhost / cloud metadata URLs from being called by our server
    private String validateWebhookUrl(String raw) {
        try {
            URI uri = URI.create(raw.trim());
            String scheme = uri.getScheme();
            String host = uri.getHost();
            if (scheme == null || (!scheme.equals("https") && !scheme.equals("http")) || host == null) {
                throw new BadRequestException("Webhook URL must start with http:// or https://");
            }
            String lower = host.toLowerCase();
            if (lower.equals("localhost") || lower.startsWith("127.") || lower.equals("0.0.0.0")
                    || lower.startsWith("169.254.") || lower.equals("::1")) {
                throw new BadRequestException("Local or internal URLs are not allowed for webhooks");
            }
            return uri.toString();
        } catch (IllegalArgumentException e) {
            throw new BadRequestException("Invalid webhook URL");
        }
    }
}