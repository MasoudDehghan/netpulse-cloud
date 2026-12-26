package io.netpulse.cloud.api.controller;

import io.netpulse.cloud.api.generated.TelemetryApi;
import io.netpulse.cloud.api.generated.model.PublishTelemetryRequest;
import io.netpulse.cloud.api.generated.model.TelemetryAcceptedResponse;
import io.netpulse.cloud.application.service.TelemetryIngestService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class TelemetryController implements TelemetryApi {
    private final TelemetryIngestService ingestor;
    public TelemetryController(TelemetryIngestService ingestor) { this.ingestor = ingestor; }
    @Override public ResponseEntity<TelemetryAcceptedResponse> publishTelemetry(PublishTelemetryRequest request) {
        return ResponseEntity.accepted().body(new TelemetryAcceptedResponse(
                ingestor.accept(request.getDeviceId(), request.getCpuPercent())));
    }
}
