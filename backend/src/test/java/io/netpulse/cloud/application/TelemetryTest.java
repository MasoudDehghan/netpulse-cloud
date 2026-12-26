package io.netpulse.cloud.application;

import io.netpulse.cloud.application.service.AlertEvaluator;
import io.netpulse.cloud.application.service.DeviceInventoryService;
import io.netpulse.cloud.application.service.TelemetryIngestService;
import io.netpulse.cloud.domain.event.DeviceMetricRecorded;
import io.netpulse.cloud.domain.exception.DeviceNotFoundException;
import io.netpulse.cloud.domain.port.TelemetryPublisherPort;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class TelemetryTest {
    @Test void thresholdIsInclusiveAndPreservesEventIdentity() {
        var id = UUID.randomUUID(); var device = UUID.randomUUID(); var time = Instant.now();
        assertThat(AlertEvaluator.evaluate(new DeviceMetricRecorded(id, device, 0, time))).isEmpty();
        assertThat(AlertEvaluator.evaluate(new DeviceMetricRecorded(id, device, 84.99, time))).isEmpty();
        var alert = AlertEvaluator.evaluate(new DeviceMetricRecorded(id, device, 85, time)).orElseThrow();
        assertThat(alert.eventId()).isEqualTo(id);
        assertThat(alert.deviceId()).isEqualTo(device);
        assertThat(alert.cpuPercent()).isEqualTo(85);
        assertThat(alert.recordedAt()).isEqualTo(time);

        var maximumAlert = AlertEvaluator.evaluate(new DeviceMetricRecorded(id, device, 100, time)).orElseThrow();
        assertThat(maximumAlert.eventId()).isEqualTo(id);
        assertThat(maximumAlert.deviceId()).isEqualTo(device);
        assertThat(maximumAlert.cpuPercent()).isEqualTo(100);
        assertThat(maximumAlert.recordedAt()).isEqualTo(time);
    }

    @Test void eventRejectsInvalidValues() {
        assertThatThrownBy(() -> new DeviceMetricRecorded(UUID.randomUUID(), UUID.randomUUID(), -0.01, Instant.now()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new DeviceMetricRecorded(UUID.randomUUID(), UUID.randomUUID(), Double.NaN, Instant.now()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new DeviceMetricRecorded(UUID.randomUUID(), UUID.randomUUID(), 101, Instant.now()))
                .isInstanceOf(IllegalArgumentException.class);
    }


    @Test void ingestorChecksInventoryAndPublishesTheSameEventId() {
        var inventory = mock(DeviceInventoryService.class); var publisher = mock(TelemetryPublisherPort.class);
        var id = UUID.randomUUID();
        var result = new TelemetryIngestService(inventory, publisher).accept(id, 90);
        var captured = ArgumentCaptor.forClass(DeviceMetricRecorded.class);
        verify(inventory).getDeviceById(id); verify(publisher).publish(captured.capture());
        assertThat(captured.getValue().deviceId()).isEqualTo(id);
        assertThat(captured.getValue().eventId()).isEqualTo(result);
    }
    @Test void unknownDeviceIsNeverPublished() {
        var inventory = mock(DeviceInventoryService.class); var publisher = mock(TelemetryPublisherPort.class);
        var id = UUID.randomUUID();
        when(inventory.getDeviceById(id)).thenThrow(new DeviceNotFoundException(id));
        assertThatThrownBy(() -> new TelemetryIngestService(inventory, publisher).accept(id, 90))
                .isInstanceOf(DeviceNotFoundException.class);
        verifyNoInteractions(publisher);
    }
}
