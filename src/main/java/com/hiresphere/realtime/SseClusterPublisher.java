package com.hiresphere.realtime;

public interface SseClusterPublisher {
    void publishNudge(Long userId);
    void publishCloseAll(Long userId);
}