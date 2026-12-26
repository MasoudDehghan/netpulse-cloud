package io.netpulse.cloud.domain.event;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/** Internal Kafka event; intentionally independent of web and persistence frameworks. */

public record DeviceMetricRecorded(UUID eventId, UUID deviceId, double cpuPercent, Instant recordedAt) {
    public DeviceMetricRecorded {
        Objects.requireNonNull(eventId, "eventId");
        Objects.requireNonNull(deviceId, "deviceId");
        Objects.requireNonNull(recordedAt, "recordedAt");
        if (!Double.isFinite(cpuPercent) || cpuPercent < 0 || cpuPercent > 100)
            throw new IllegalArgumentException("cpuPercent must be between 0 and 100");
    }
}
