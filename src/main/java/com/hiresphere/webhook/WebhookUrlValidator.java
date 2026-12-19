package com.hiresphere.webhook;

import com.hiresphere.common.exception.BadRequestException;

import java.net.Inet4Address;
import java.net.Inet6Address;
import java.net.InetAddress;
import java.net.URI;
import java.net.UnknownHostException;
import java.util.Locale;

public final class WebhookUrlValidator {

    private WebhookUrlValidator() {
    }

    public static URI validate(String rawUrl) {
        if (rawUrl == null || rawUrl.isBlank()) {
            throw new BadRequestException("Webhook URL is required");
        }

        URI uri;
        try {
            uri = URI.create(rawUrl.trim());
        } catch (IllegalArgumentException e) {
            throw new BadRequestException("Invalid webhook URL format");
        }

        String scheme = uri.getScheme() != null ? uri.getScheme().toLowerCase(Locale.ROOT) : "";
        if (!"https".equals(scheme) && !"http".equals(scheme)) {
            throw new BadRequestException("Webhook URL must use http or https");
        }
        if (uri.getUserInfo() != null) {
            throw new BadRequestException("Webhook URL must not contain embedded credentials");
        }

        String host = uri.getHost();
        if (host == null || host.isBlank()) {
            throw new BadRequestException("Webhook URL must include a valid host");
        }

        String lowerHost = host.toLowerCase(Locale.ROOT);
        if ("localhost".equals(lowerHost)
                || lowerHost.endsWith(".localhost")
                || lowerHost.endsWith(".local")
                || lowerHost.endsWith(".internal")) {
            throw new BadRequestException("Webhook URL cannot target internal or localhost addresses");
        }

        InetAddress[] addresses;
        try {
            addresses = InetAddress.getAllByName(host);
        } catch (UnknownHostException e) {
            throw new BadRequestException("Webhook host could not be resolved");
        }
        if (addresses.length == 0) {
            throw new BadRequestException("Webhook host resolved to no addresses");
        }

        for (InetAddress address : addresses) {
            if (isBlockedAddress(address)) {
                throw new BadRequestException("Webhook URL resolves to a restricted private or internal network address");
            }
        }
        return uri;
    }

    static boolean isBlockedAddress(InetAddress address) {
        if (address.isAnyLocalAddress()
                || address.isLoopbackAddress()
                || address.isLinkLocalAddress()
                || address.isSiteLocalAddress()
                || address.isMulticastAddress()) {
            return true;
        }

        byte[] bytes = address.getAddress();
        if (address instanceof Inet4Address && bytes.length == 4) {
            int b0 = Byte.toUnsignedInt(bytes[0]);
            int b1 = Byte.toUnsignedInt(bytes[1]);
            // 100.64.0.0/10 (Carrier-Grade NAT / cloud internal)
            if (b0 == 100 && (b1 & 0xC0) == 64) {
                return true;
            }
            // 0.0.0.0/8 ("this network")
            if (b0 == 0) {
                return true;
            }
        }

        if (address instanceof Inet6Address && bytes.length == 16) {
            int b0 = Byte.toUnsignedInt(bytes[0]);
            // fc00::/7 (Unique Local IPv6 addresses)
            if ((b0 & 0xFE) == 0xFC) {
                return true;
            }
        }

        return false;
    }
}