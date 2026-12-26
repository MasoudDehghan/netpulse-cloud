package io.netpulse.cloud.domain.exception;

public class TelemetryPublishException extends RuntimeException {
    public TelemetryPublishException(String message, Throwable cause) {
        super(message, cause);
    }
}
