package com.hiresphere.webhook;

import com.hiresphere.common.exception.BadRequestException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.net.InetAddress;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class WebhookUrlValidatorTest {

    @ParameterizedTest
    @ValueSource(strings = {
            "http://localhost:8080/hook",
            "http://127.0.0.1/admin",
            "http://10.0.0.5/internal",
            "http://172.16.0.12/internal",
            "http://192.168.1.10/router",
            "http://169.254.169.254/latest/meta-data/",
            "http://100.64.0.1/cgnat",
            "http://[::1]:8080/hook",
            "http://[fc00::1]/ula",
            "file:///etc/passwd",
            "https://user:pass@example.com/hook",
            "https://service.internal/webhook"
    })
    void shouldRejectPrivateLoopbackMetadataAndUnsafeUrls(String unsafeUrl) {
        assertThatThrownBy(() -> WebhookUrlValidator.validate(unsafeUrl))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void shouldAllowPublicIpAddresses() throws Exception {
        assertThat(WebhookUrlValidator.isBlockedAddress(InetAddress.getByName("8.8.8.8"))).isFalse();
        assertThat(WebhookUrlValidator.isBlockedAddress(InetAddress.getByName("1.1.1.1"))).isFalse();
    }
}