package io.netpulse.cloud.api;

import io.netpulse.cloud.api.controller.DeviceController;
import io.netpulse.cloud.api.mapper.DeviceApiMapper;
import io.netpulse.cloud.api.error.GlobalExceptionHandler;
import io.netpulse.cloud.application.service.DeviceInventoryService;
import io.netpulse.cloud.domain.model.FleetSummary;
import io.netpulse.cloud.infrastructure.security.SecurityConfiguration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(controllers = DeviceController.class)
@Import({DeviceApiMapper.class, GlobalExceptionHandler.class, SecurityConfiguration.class})
class DeviceAuthorizationTest {
    @Autowired MockMvc mvc;
    @MockitoBean DeviceInventoryService inventory;
    @MockitoBean JwtDecoder decoder;

    @BeforeEach
    void setup() {
        when(decoder.decode("operator-token")).thenReturn(token("operator-token", "OPERATOR"));
        when(decoder.decode("admin-token")).thenReturn(token("admin-token", "ADMIN"));
        when(decoder.decode("no-role-token")).thenReturn(token("no-role-token", "OTHER"));
        when(decoder.decode("invalid-token")).thenThrow(new BadJwtException("invalid signature"));
        when(inventory.getFleetSummary()).thenReturn(new FleetSummary(0, 0, 0, 0, 0));
    }

    private static Jwt token(String value, String role) {
        return Jwt.withTokenValue(value).header("alg", "RS256").subject("user")
                .issuedAt(Instant.now()).expiresAt(Instant.now().plusSeconds(300))
                .claim("realm_access", Map.of("roles", List.of(role))).build();
    }

    @Test void anonymousAndInvalidTokensAreRejected() throws Exception {
        mvc.perform(get("/api/v1/devices/fleet-summary")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/devices/fleet-summary").header("Authorization", "Bearer invalid-token"))
                .andExpect(status().isUnauthorized());
    }
    @Test void operatorCanReadButCannotWrite() throws Exception {
        mvc.perform(get("/api/v1/devices/fleet-summary").header("Authorization", "Bearer operator-token"))
                .andExpect(status().isOk());
        mvc.perform(post("/api/v1/devices").header("Authorization", "Bearer operator-token"))
                .andExpect(status().isForbidden());
    }
    @Test void adminCanReadAndPassWriteAuthorization() throws Exception {
        mvc.perform(get("/api/v1/devices/fleet-summary").header("Authorization", "Bearer admin-token"))
                .andExpect(status().isOk());
        // Missing body gives 400 only after authorization has allowed the request.
        mvc.perform(post("/api/v1/devices").header("Authorization", "Bearer admin-token")
                        .contentType("application/json"))
                .andExpect(status().isBadRequest());
    }
    @Test void authenticatedUserWithoutRecognisedRealmRoleCannotRead() throws Exception {
        mvc.perform(get("/api/v1/devices/fleet-summary").header("Authorization", "Bearer no-role-token"))
                .andExpect(status().isForbidden());
    }
    @Test void localBrowserPreflightIsAllowed() throws Exception {
        mvc.perform(options("/api/v1/devices").header("Origin", "http://localhost:4200")
                        .header("Access-Control-Request-Method", "GET")
                        .header("Access-Control-Request-Headers", "authorization"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:4200"));
    }
}
