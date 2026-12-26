package io.netpulse.cloud.api.controller;

import io.netpulse.cloud.infrastructure.telemetry.LiveAlertHub;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/** Generator maps text/event-stream to String, so this endpoint uses explicit MVC SSE binding. */
@RestController
public class AlertStreamController {
    private final LiveAlertHub hub;
    public AlertStreamController(LiveAlertHub hub) { this.hub = hub; }
    @GetMapping(value = "/api/v1/alerts/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter streamAlerts() { return hub.subscribe(); }
}
