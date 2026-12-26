package io.netpulse.cloud.infrastructure;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.netpulse.cloud.domain.event.DeviceAlert;
import io.netpulse.cloud.domain.event.DeviceMetricRecorded;
import io.netpulse.cloud.infrastructure.telemetry.KafkaAlertConsumer;
import io.netpulse.cloud.infrastructure.telemetry.KafkaTelemetryConfig;
import io.netpulse.cloud.infrastructure.telemetry.KafkaTelemetryPublisher;
import io.netpulse.cloud.infrastructure.telemetry.LiveAlertHub;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.autoconfigure.flyway.FlywayAutoConfiguration;
import org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration;
import org.springframework.boot.autoconfigure.orm.jpa.HibernateJpaAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.testcontainers.kafka.KafkaContainer;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.*;

@SpringBootTest(classes = KafkaTelemetryIT.Config.class, webEnvironment = SpringBootTest.WebEnvironment.NONE,
        properties = {"spring.kafka.consumer.auto-offset-reset=earliest", "spring.kafka.consumer.enable-auto-commit=false",
                "spring.kafka.listener.ack-mode=record", "spring.kafka.producer.key-serializer=org.apache.kafka.common.serialization.StringSerializer",
                "spring.kafka.producer.value-serializer=org.apache.kafka.common.serialization.StringSerializer",
                "spring.kafka.consumer.key-deserializer=org.apache.kafka.common.serialization.StringDeserializer",
                "spring.kafka.consumer.value-deserializer=org.apache.kafka.common.serialization.StringDeserializer"})
class KafkaTelemetryIT {
    @SpringBootConfiguration
    @EnableAutoConfiguration(exclude = {DataSourceAutoConfiguration.class, HibernateJpaAutoConfiguration.class, FlywayAutoConfiguration.class})
    @Import({KafkaTelemetryConfig.class, KafkaTelemetryPublisher.class, KafkaAlertConsumer.class})
    static class Config { }

    static KafkaContainer container;
    static String bootstrap;
    @DynamicPropertySource static void kafkaProperties(DynamicPropertyRegistry registry) {
        // Optional local KRaft smoke run; normal verify uses Testcontainers and requires Docker.
        bootstrap = System.getProperty("netpulse.kafka.external");
        if (bootstrap == null || bootstrap.isBlank()) {
            container = new KafkaContainer("apache/kafka:3.9.0");
            container.start();
            bootstrap = container.getBootstrapServers();
        }
        registry.add("spring.kafka.bootstrap-servers", () -> bootstrap);
    }
    @AfterAll static void stopContainer() { if (container != null) container.stop(); }

    @Autowired KafkaTelemetryPublisher publisher;
    @Autowired KafkaTemplate<String, String> kafka;
    @Autowired ObjectMapper mapper;
    @MockitoBean LiveAlertHub hub;

    @Test void keyedEventReachesEvaluatorAndMalformedRecordReachesDlt() throws Exception {
        UUID device = UUID.randomUUID(); UUID eventId = UUID.randomUUID();
        var event = new DeviceMetricRecorded(eventId, device, 91, Instant.now());
        publisher.publish(event);
        verify(hub, timeout(60_000)).publish(argThat((DeviceAlert alert) ->
                eventId.equals(alert.eventId()) && device.equals(alert.deviceId())));

        kafka.send(KafkaTelemetryConfig.TOPIC, device.toString(), "not-json").get(10, TimeUnit.SECONDS);
        Map<String, Object> props = Map.of(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrap,
                ConsumerConfig.GROUP_ID_CONFIG, "dlt-check-" + UUID.randomUUID(),
                ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest",
                ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class,
                ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
        boolean found = false;
        try (var consumer = new KafkaConsumer<String, String>(props)) {
            consumer.subscribe(List.of(KafkaTelemetryConfig.TOPIC + "-dlt"));
            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(30);
            while (!found && System.nanoTime() < deadline) {
                for (var record : consumer.poll(Duration.ofSeconds(1))) {
                    if (device.toString().equals(record.key()) && "not-json".equals(record.value())) found = true;
                }
            }
        }
        assertThat(found).as("malformed record is delivered to DLT after bounded retries").isTrue();
    }
}
