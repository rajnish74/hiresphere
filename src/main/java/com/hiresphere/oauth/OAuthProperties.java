package com.hiresphere.oauth;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Component
@Getter
@Setter
@ConfigurationProperties(prefix = "app.oauth")
public class OAuthProperties {

    private String frontendCallbackUrl = "http://localhost:5173/oauth/callback";
    private ProviderConfig google = new ProviderConfig();
    private ProviderConfig github = new ProviderConfig();

    @Getter
    @Setter
    public static class ProviderConfig {
        private String clientId = "";
        private String clientSecret = "";

        public boolean isEnabled() {
            return clientId != null && !clientId.isBlank()
                    && clientSecret != null && !clientSecret.isBlank();
        }
    }
}