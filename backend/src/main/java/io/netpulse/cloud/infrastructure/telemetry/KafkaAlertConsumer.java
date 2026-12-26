package io.netpulse.cloud.infrastructure.telemetry;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.netpulse.cloud.application.service.AlertEvaluator;
import io.netpulse.cloud.domain.event.DeviceMetricRecorded;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.DltHandler;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.annotation.RetryableTopic;
import org.springframework.retry.annotation.Backoff;
import org.springframework.stereotype.Component;

@Component
public class KafkaAlertConsumer {
    private static final Logger log = LoggerFactory.getLogger(KafkaAlertConsumer.class);
    private final ObjectMapper mapper;
    private final LiveAlertHub hub;
    public KafkaAlertConsumer(ObjectMapper mapper, LiveAlertHub hub) { this.mapper = mapper; this.hub = hub; }

    // Non-blocking retries: a failed device's later records can overtake it.
    @RetryableTopic(attempts = "3", backoff = @Backoff(delay = 1000, multiplier = 2),
            numPartitions = "3", replicationFactor = "1")
    @KafkaListener(topics = KafkaTelemetryConfig.TOPIC, groupId = "netpulse-alert-evaluator")
    public void consume(ConsumerRecord<String, String> record) {
        final DeviceMetricRecorded event;
        try { event = mapper.readValue(record.value(), DeviceMetricRecorded.class); }
        catch (JsonProcessingException | IllegalArgumentException e) { throw new IllegalArgumentException("Invalid telemetry event", e); }
        if (!event.deviceId().toString().equals(record.key())) throw new IllegalArgumentException("Kafka key/deviceId mismatch");
        AlertEvaluator.evaluate(event).ifPresent(hub::publish);
    }

    @DltHandler
    public void deadLetter(ConsumerRecord<String, String> record) {
        // Do not log raw payloads or tokens. This demo does not store or replay DLTs.
        log.error("Telemetry sent to DLT: topic={} partition={} offset={}", record.topic(), record.partition(), record.offset());
    }
}
