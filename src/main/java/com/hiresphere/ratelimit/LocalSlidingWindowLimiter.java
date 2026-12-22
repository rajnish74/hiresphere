package com.hiresphere.ratelimit;

import java.util.ArrayDeque;
import java.util.concurrent.ConcurrentHashMap;

public final class LocalSlidingWindowLimiter {

    public record Result(boolean allowed, long remaining, long retryAfterSeconds) {
    }

    private static final int SOFT_MAX_KEYS = 50_000;
    private static final int HARD_MAX_KEYS = 200_000;

    private final ConcurrentHashMap<String, ArrayDeque<Long>> windows = new ConcurrentHashMap<>();

    public Result check(String key, int limit, long windowMs, long nowMs) {
        if (windows.size() > SOFT_MAX_KEYS) {
            evictExpired(nowMs, windowMs);
            if (windows.size() > HARD_MAX_KEYS) {
                windows.clear();
            }
        }
        ArrayDeque<Long> deque = windows.computeIfAbsent(key, k -> new ArrayDeque<>());
        synchronized (deque) {
            while (!deque.isEmpty() && deque.peekFirst() <= nowMs - windowMs) {
                deque.pollFirst();
            }
            if (deque.size() < limit) {
                deque.addLast(nowMs);
                return new Result(true, limit - deque.size(), 0);
            }
            long retryMs = Math.max(1000L, windowMs - (nowMs - deque.peekFirst()));
            return new Result(false, 0, (retryMs + 999) / 1000);
        }
    }

    private void evictExpired(long nowMs, long windowMs) {
        windows.entrySet().removeIf(e -> {
            ArrayDeque<Long> d = e.getValue();
            synchronized (d) {
                Long last = d.peekLast();
                return last == null || last <= nowMs - windowMs;
            }
        });
    }
}