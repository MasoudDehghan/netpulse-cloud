package io.netpulse.cloud.domain.port;

import io.netpulse.cloud.domain.event.DeviceMetricRecorded;

public interface TelemetryPublisherPort {
    void publish(DeviceMetricRecorded event);
}
