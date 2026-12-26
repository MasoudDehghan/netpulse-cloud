package io.netpulse.cloud.infrastructure.telemetry;

import io.netpulse.cloud.domain.event.DeviceAlert;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.Set;
import java.util.concurrent.*;

/** Best-effort per-instance live notifications. Not durable, replayable or a shared broadcast. */

@Component
public class LiveAlertHub {
    private static final Logger log = LoggerFactory.getLogger(LiveAlertHub.class);
    private final Set<SseEmitter> subscribers = ConcurrentHashMap.newKeySet();
    private final ThreadPoolExecutor executor = new ThreadPoolExecutor(1, 1, 0, TimeUnit.SECONDS,
            new ArrayBlockingQueue<>(100), r -> { var t = new Thread(r, "alert-sse"); t.setDaemon(true); return t; });

    public synchronized SseEmitter subscribe() {
        if (subscribers.size() >= 50) throw new IllegalStateException("Alert stream subscriber limit reached");
        SseEmitter emitter = new SseEmitter(60_000L);
        subscribers.add(emitter);
        emitter.onCompletion(() -> subscribers.remove(emitter));
        emitter.onTimeout(() -> { subscribers.remove(emitter); emitter.complete(); });
        emitter.onError(e -> subscribers.remove(emitter));
        try { emitter.send(SseEmitter.event().name("connected").data("ready")); }
        catch (IOException | IllegalStateException e) { subscribers.remove(emitter); emitter.completeWithError(e); }
        return emitter;
    }

    public void publish(DeviceAlert alert) {
        try {
            executor.execute(() -> {
                for (SseEmitter emitter : subscribers) {
                    try { emitter.send(SseEmitter.event().name("alert").data(alert, MediaType.APPLICATION_JSON)); }
                    catch (IOException | IllegalStateException e) { subscribers.remove(emitter); emitter.completeWithError(e); }
                }
            });
        } catch (RejectedExecutionException e) {
            // Explicit best-effort policy: never block the Kafka listener or pretend this is durable.
            log.warn("Alert SSE queue is full; live notification dropped");
        }
    }

    @PreDestroy
    public void shutdown() {
        subscribers.forEach(SseEmitter::complete);
        subscribers.clear();
        executor.shutdownNow();
    }
}
