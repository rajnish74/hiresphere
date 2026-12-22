package com.hiresphere.ratelimit;


public final class ClientIpResolver {

    private ClientIpResolver() {
    }

    public static String resolve(String remoteAddr, String forwardedFor, int trustedProxyHops) {
        String fallback = (remoteAddr == null || remoteAddr.isBlank()) ? "unknown" : remoteAddr.trim();
        if (trustedProxyHops <= 0 || forwardedFor == null || forwardedFor.isBlank()) {
            return fallback;
        }
        String[] parts = forwardedFor.split(",");
        int index = parts.length - trustedProxyHops;
        if (index < 0) {
            return fallback;
        }
        String candidate = parts[index].trim();
        return candidate.isEmpty() ? fallback : candidate;
    }
}