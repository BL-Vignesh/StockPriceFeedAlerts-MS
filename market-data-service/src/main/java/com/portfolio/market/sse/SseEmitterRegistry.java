package com.portfolio.market.sse;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Component
@Slf4j
public class SseEmitterRegistry {

    private final Map<Long, SseEmitter> emitters = new ConcurrentHashMap<>();

    public SseEmitter register(Long userId) {
        SseEmitter emitter = new SseEmitter(Long.MAX_VALUE); // infinity

        emitter.onCompletion(() -> {
            emitters.remove(userId);
            log.info("SSE connection closed for userId={}", userId);
        });
        emitter.onTimeout(() -> {
            emitters.remove(userId);
            log.info("SSE connection timed out for userId={}", userId);
        });
        emitter.onError(e -> {
            emitters.remove(userId);
            log.warn("SSE error for userId={}: {}", userId, e.getMessage());
        });

        emitters.put(userId, emitter);
        log.info("SSE client registered for userId={}", userId);
        return emitter;
    }

    public void sendPriceUpdate(Long userId, Object data) {
        SseEmitter emitter = emitters.get(userId);
        if (emitter == null) {
            log.debug("No SSE connection found for userId={}, skipping price-update", userId);
            return;
        }
        try {
            emitter.send(SseEmitter.event()
                    .name("price-update")
                    .data(data));
        } catch (IOException e) {
            emitters.remove(userId);
            log.warn("Failed to send price-update to userId={}, removed emitter", userId);
        }
    }

    public void sendAlert(Long userId, Object data) {
        SseEmitter emitter = emitters.get(userId);
        if (emitter == null) {
            log.debug("No SSE connection found for userId={}, skipping alert", userId);
            return;
        }
        try {
            emitter.send(SseEmitter.event()
                    .name("alert")
                    .data(data));
        } catch (IOException e) {
            emitters.remove(userId);
            log.warn("Failed to send alert to userId={}, removed emitter", userId);
        }
    }

    public boolean hasActiveConnection(Long userId) {
        return emitters.containsKey(userId);
    }
}
