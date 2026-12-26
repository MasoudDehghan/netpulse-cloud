package io.netpulse.cloud.api;

import io.netpulse.cloud.api.controller.AlertStreamController;
import io.netpulse.cloud.api.controller.TelemetryController;
import io.netpulse.cloud.api.error.GlobalExceptionHandler;
import io.netpulse.cloud.application.service.TelemetryIngestService;
import io.netpulse.cloud.domain.exception.TelemetryPublishException;
import io.netpulse.cloud.infrastructure.security.SecurityConfiguration;
import io.netpulse.cloud.infrastructure.telemetry.LiveAlertHub;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(controllers = {TelemetryController.class, AlertStreamController.class})
@Import({GlobalExceptionHandler.class, SecurityConfiguration.class})
class TelemetryAuthorizationTest {
    @Autowired MockMvc mvc;
    @MockitoBean JwtDecoder decoder;
    @MockitoBean TelemetryIngestService ingestor;
    @MockitoBean LiveAlertHub hub;
    private Jwt token(String value, String role) {
        return Jwt.withTokenValue(value).header("alg", "RS256").subject("user")
            .issuedAt(Instant.now()).expiresAt(Instant.now().plusSeconds(300))
            .claim("realm_access", Map.of("roles", List.of(role))).build();
    }
    @Test void permissionsAndValidation() throws Exception {
        when(decoder.decode("op")).thenReturn(token("op", "OPERATOR"));
        when(decoder.decode("admin")).thenReturn(token("admin", "ADMIN"));
        String valid = "{\"deviceId\":\"" + UUID.randomUUID() + "\",\"cpuPercent\":90}";
        mvc.perform(post("/api/v1/telemetry").contentType("application/json").content(valid)).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/v1/telemetry").header("Authorization", "Bearer op").contentType("application/json").content(valid)).andExpect(status().isForbidden());
        mvc.perform(post("/api/v1/telemetry").header("Authorization", "Bearer admin").contentType("application/json").content("{\"cpuPercent\":101}"))
                .andExpect(status().isBadRequest());
        UUID accepted = UUID.randomUUID(); when(ingestor.accept(any(), anyDouble())).thenReturn(accepted);
        mvc.perform(post("/api/v1/telemetry").header("Authorization", "Bearer admin").contentType("application/json").content(valid))
                .andExpect(status().isAccepted()).andExpect(jsonPath("$.eventId").value(accepted.toString()));
        mvc.perform(get("/api/v1/alerts/stream")).andExpect(status().isUnauthorized());
        when(hub.subscribe()).thenReturn(new SseEmitter());
        mvc.perform(get("/api/v1/alerts/stream").header("Authorization", "Bearer op"))
                .andExpect(status().isOk()).andExpect(request().asyncStarted());
    }

    @Test void authenticatedUserWithUnrecognizedRoleCannotOpenAlertStream() throws Exception {
        when(decoder.decode("unknown-role")).thenReturn(token("unknown-role", "OTHER"));

        mvc.perform(get("/api/v1/alerts/stream").header("Authorization", "Bearer unknown-role"))
                .andExpect(status().isForbidden());
        verifyNoInteractions(hub);
    }

    @Test void adminCanOpenAlertStream() throws Exception {
        when(decoder.decode("admin")).thenReturn(token("admin", "ADMIN"));
        when(hub.subscribe()).thenReturn(new SseEmitter());

        mvc.perform(get("/api/v1/alerts/stream").header("Authorization", "Bearer admin"))
                .andExpect(status().isOk())
                .andExpect(request().asyncStarted());
        verify(hub).subscribe();
    }

    @Test void brokerFailureIsServiceUnavailable() throws Exception {
        when(decoder.decode("admin")).thenReturn(token("admin", "ADMIN"));
        when(ingestor.accept(any(), anyDouble())).thenThrow(new TelemetryPublishException("internal", new RuntimeException()));
        mvc.perform(post("/api/v1/telemetry").header("Authorization", "Bearer admin").contentType("application/json")
                .content("{\"deviceId\":\"" + UUID.randomUUID() + "\",\"cpuPercent\":90}"))
                .andExpect(status().isServiceUnavailable()).andExpect(jsonPath("$.errorCode").value("TELEMETRY_UNAVAILABLE"));
    }
}
