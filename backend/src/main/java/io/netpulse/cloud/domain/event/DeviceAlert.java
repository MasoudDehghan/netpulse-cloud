package io.netpulse.cloud.domain.event;

import java.time.Instant;
import java.util.UUID;

public record DeviceAlert(UUID eventId, UUID deviceId, double cpuPercent, Instant recordedAt) {
}
