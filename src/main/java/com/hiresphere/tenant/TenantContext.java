package com.hiresphere.tenant;

public final class TenantContext {

    public record TenantSnapshot(Long userId, Long companyId, String role) {}

    private static final ThreadLocal<TenantSnapshot> HOLDER = new ThreadLocal<>();

    private TenantContext() {}

    public static void set(Long userId, Long companyId, String role) {
        HOLDER.set(new TenantSnapshot(userId, companyId, role));
    }

    public static TenantSnapshot current() {
        return HOLDER.get();
    }

    public static Long companyId() {
        TenantSnapshot snap = HOLDER.get();
        return snap == null ? null : snap.companyId();
    }

    public static Long userId() {
        TenantSnapshot snap = HOLDER.get();
        return snap == null ? null : snap.userId();
    }

    public static void clear() {
        HOLDER.remove();
    }
}