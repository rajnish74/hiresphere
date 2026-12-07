package com.hiresphere.interviewroom.service;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class InterviewRoomHub {

    private static final long TIMEOUT_MS = Duration.ofHours(2).toMillis();

    // interviewId -> (userId -> SseEmitter)
    private final Map<Long, Map<Long, SseEmitter>> rooms = new ConcurrentHashMap<>();

    public SseEmitter join(Long interviewId, Long userId) {
        SseEmitter emitter = new SseEmitter(TIMEOUT_MS);
        Map<Long, SseEmitter> peers = rooms.computeIfAbsent(interviewId, id -> new ConcurrentHashMap<>());

        SseEmitter previous = peers.put(userId, emitter);
        if (previous != null) {
            previous.complete();
        }

        Runnable cleanup = () -> leave(interviewId, userId, emitter);
        emitter.onCompletion(cleanup);
        emitter.onTimeout(() -> {
            cleanup.run();
            emitter.complete();
        });
        emitter.onError(err -> cleanup.run());

        send(interviewId, userId, emitter, "ready", "ok");

        for (Map.Entry<Long, SseEmitter> entry : Map.copyOf(peers).entrySet()) {
            if (!entry.getKey().equals(userId)) {
                send(interviewId, entry.getKey(), entry.getValue(), "peer_joined", "online");
                send(interviewId, userId, emitter, "peer_joined", "online");
            }
        }

        return emitter;
    }

    public void relay(Long interviewId, Long senderUserId, String type, String payload) {
        Map<Long, SseEmitter> peers = rooms.get(interviewId);
        if (peers == null) return;
        String safePayload = payload == null ? "" : payload;
        for (Map.Entry<Long, SseEmitter> entry : Map.copyOf(peers).entrySet()) {
            if (!entry.getKey().equals(senderUserId)) {
                send(interviewId, entry.getKey(), entry.getValue(), type, safePayload);
            }
        }
    }

    public void closeRoom(Long interviewId) {
        Map<Long, SseEmitter> peers = rooms.remove(interviewId);
        if (peers == null) return;
        for (Map.Entry<Long, SseEmitter> entry : Map.copyOf(peers).entrySet()) {
            try {
                entry.getValue().send(SseEmitter.event().name("room_ended").data("completed"));
                entry.getValue().complete();
            } catch (IOException | IllegalStateException ignored) {
            }
        }
    }

    @Scheduled(fixedDelay = 25000)
    public void heartbeat() {
        for (Map.Entry<Long, Map<Long, SseEmitter>> room : Map.copyOf(rooms).entrySet()) {
            for (Map.Entry<Long, SseEmitter> peer : Map.copyOf(room.getValue()).entrySet()) {
                try {
                    peer.getValue().send(SseEmitter.event().comment("keep-alive"));
                } catch (IOException | IllegalStateException e) {
                    leave(room.getKey(), peer.getKey(), peer.getValue());
                }
            }
        }
    }

    private void send(Long interviewId, Long userId, SseEmitter emitter, String eventName, String data) {
        try {
            emitter.send(SseEmitter.event().name(eventName).data(data));
        } catch (IOException | IllegalStateException e) {
            leave(interviewId, userId, emitter);
        }
    }

    private void leave(Long interviewId, Long userId, SseEmitter emitter) {
        Map<Long, SseEmitter> peers = rooms.get(interviewId);
        if (peers == null) return;
        if (peers.remove(userId, emitter)) {
            for (Map.Entry<Long, SseEmitter> other : Map.copyOf(peers).entrySet()) {
                send(interviewId, other.getKey(), other.getValue(), "peer_left", "offline");
            }
            if (peers.isEmpty()) {
                rooms.remove(interviewId, peers);
            }
        }
    }
}