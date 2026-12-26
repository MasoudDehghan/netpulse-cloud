package io.netpulse.cloud.infrastructure.telemetry;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.netpulse.cloud.domain.event.DeviceMetricRecorded;
import io.netpulse.cloud.domain.exception.TelemetryPublishException;
import io.netpulse.cloud.domain.port.TelemetryPublisherPort;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

@Component
public class KafkaTelemetryPublisher implements TelemetryPublisherPort {
    private final KafkaTemplate<String, String> kafka;
    private final ObjectMapper mapper;
    public KafkaTelemetryPublisher(KafkaTemplate<String, String> kafka, ObjectMapper mapper) {
        this.kafka = kafka;
        this.mapper = mapper;
    }

    @Override
    public void publish(DeviceMetricRecorded event) {
        try{
            String json = mapper.writeValueAsString(event);
            kafka.send(KafkaTelemetryConfig.TOPIC, event.deviceId().toString(), json).get(5, TimeUnit.SECONDS);
        }
        catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new TelemetryPublishException("Interrupted while waiting for Kafka acknowledgement", e);
        } catch (JsonProcessingException | ExecutionException | TimeoutException | RuntimeException e) {
            // A timeout does not prove the broker rejected the record.
            throw new TelemetryPublishException("Kafka publication failed or timed out; delivery may be uncertain", e);
        }
    }
}
