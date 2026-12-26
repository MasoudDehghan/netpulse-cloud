package io.netpulse.cloud.application.service;

import io.netpulse.cloud.domain.event.DeviceAlert;
import io.netpulse.cloud.domain.event.DeviceMetricRecorded;
import java.util.Optional;

/** Pure threshold rule; no persistence, deduplication or alert resolution yet. */
public final class AlertEvaluator {
    private AlertEvaluator() { }
    public static Optional<DeviceAlert> evaluate(DeviceMetricRecorded event) {
        return event.cpuPercent() >= 85.0
                ? Optional.of(new DeviceAlert(event.eventId(), event.deviceId(), event.cpuPercent(), event.recordedAt()))
                : Optional.empty();
    }
}
