package io.netpulse.cloud.infrastructure.telemetry;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class KafkaTelemetryConfig {
    public static final String TOPIC = "netpulse.telemetry.v1";
    @Bean
    NewTopic telemetryTopic() {
        return new NewTopic(TOPIC, 3, (short) 1);
    }
}
