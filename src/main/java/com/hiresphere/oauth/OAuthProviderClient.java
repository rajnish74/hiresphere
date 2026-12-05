package com.hiresphere.oauth;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.hiresphere.common.exception.AppException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;

import java.util.Arrays;

@Component
public class OAuthProviderClient {

    private final RestClient restClient = RestClient.create();

    public record OAuthProfile(
            String provider,
            String providerUserId,
            String email,
            String fullName,
            String username,
            String avatarUrl
    ) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record TokenResponse(String access_token) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record GoogleUserInfo(String sub, String email, String name, String picture) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record GithubUserInfo(Long id, String login, String name, String email, String avatar_url) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record GithubEmail(String email, boolean primary, boolean verified) {}

    public OAuthProfile fetchGoogleProfile(String code, String redirectUri, OAuthProperties.ProviderConfig cfg) {
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("code", code);
        form.add("client_id", cfg.getClientId());
        form.add("client_secret", cfg.getClientSecret());
        form.add("redirect_uri", redirectUri);
        form.add("grant_type", "authorization_code");

        TokenResponse tokenRes = restClient.post()
                .uri("https://oauth2.googleapis.com/token")
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .body(form)
                .retrieve()
                .body(TokenResponse.class);

        if (tokenRes == null || tokenRes.access_token() == null || tokenRes.access_token().isBlank()) {
            throw new AppException(HttpStatus.BAD_GATEWAY, "Failed to verify Google authorization code");
        }

        GoogleUserInfo userInfo = restClient.get()
                .uri("https://www.googleapis.com/oauth2/v3/userinfo")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenRes.access_token())
                .retrieve()
                .body(GoogleUserInfo.class);

        if (userInfo == null || userInfo.sub() == null || userInfo.email() == null) {
            throw new AppException(HttpStatus.BAD_GATEWAY, "Google did not return a verified email");
        }

        String email = userInfo.email().trim().toLowerCase();
        String name = (userInfo.name() != null && !userInfo.name().isBlank())
                ? userInfo.name()
                : email.substring(0, email.indexOf('@'));

        return new OAuthProfile("GOOGLE", userInfo.sub(), email, name, null, userInfo.picture());
    }

    public OAuthProfile fetchGithubProfile(String code, String redirectUri, OAuthProperties.ProviderConfig cfg) {
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("code", code);
        form.add("client_id", cfg.getClientId());
        form.add("client_secret", cfg.getClientSecret());
        form.add("redirect_uri", redirectUri);

        TokenResponse tokenRes = restClient.post()
                .uri("https://github.com/login/oauth/access_token")
                .header(HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_VALUE)
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .body(form)
                .retrieve()
                .body(TokenResponse.class);

        if (tokenRes == null || tokenRes.access_token() == null || tokenRes.access_token().isBlank()) {
            throw new AppException(HttpStatus.BAD_GATEWAY, "Failed to verify GitHub authorization code");
        }

        GithubUserInfo userInfo = restClient.get()
                .uri("https://api.github.com/user")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenRes.access_token())
                .header(HttpHeaders.ACCEPT, "application/vnd.github+json")
                .retrieve()
                .body(GithubUserInfo.class);

        if (userInfo == null || userInfo.id() == null) {
            throw new AppException(HttpStatus.BAD_GATEWAY, "Failed to load GitHub profile");
        }

        String email = userInfo.email();
        if (email == null || email.isBlank()) {
            email = fetchGithubPrimaryEmail(tokenRes.access_token());
        }
        if (email == null || email.isBlank()) {
            throw new AppException(HttpStatus.BAD_REQUEST, "No verified email found on your GitHub account");
        }

        String name = (userInfo.name() != null && !userInfo.name().isBlank())
                ? userInfo.name()
                : (userInfo.login() != null && !userInfo.login().isBlank()
                ? userInfo.login()
                : email.substring(0, email.indexOf('@')));

        return new OAuthProfile(
                "GITHUB",
                String.valueOf(userInfo.id()),
                email.trim().toLowerCase(),
                name,
                userInfo.login(),
                userInfo.avatar_url()
        );
    }

    private String fetchGithubPrimaryEmail(String accessToken) {
        GithubEmail[] emails = restClient.get()
                .uri("https://api.github.com/user/emails")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .header(HttpHeaders.ACCEPT, "application/vnd.github+json")
                .retrieve()
                .body(GithubEmail[].class);

        if (emails == null) return null;
        return Arrays.stream(emails)
                .filter(GithubEmail::verified)
                .sorted((a, b) -> Boolean.compare(b.primary(), a.primary()))
                .map(GithubEmail::email)
                .filter(e -> e != null && !e.isBlank())
                .findFirst()
                .orElse(null);
    }
}