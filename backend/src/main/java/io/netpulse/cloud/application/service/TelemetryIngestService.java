package io.netpulse.cloud.application.service;

import io.netpulse.cloud.domain.event.DeviceMetricRecorded;
import io.netpulse.cloud.domain.port.TelemetryPublisherPort;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.UUID;

@Service
public class TelemetryIngestService {
    private final DeviceInventoryService inventory;
    private final TelemetryPublisherPort publisher;

    public TelemetryIngestService(DeviceInventoryService inventory, TelemetryPublisherPort publisher) {
        this.inventory = inventory;
        this.publisher = publisher;
    }

    public UUID accept(UUID deviceId, double cpuPercent) {
        // An inventory read and a Kafka write are not an atomic transaction.
        inventory.getDeviceById(deviceId);
        var event = new DeviceMetricRecorded(UUID.randomUUID(), deviceId, cpuPercent, Instant.now());
        publisher.publish(event);
        return event.eventId();
    }
}
