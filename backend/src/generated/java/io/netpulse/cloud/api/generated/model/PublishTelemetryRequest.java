package io.netpulse.cloud.api.generated.model;

import java.net.URI;
import java.util.Objects;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonCreator;
import java.util.UUID;
import org.springframework.lang.Nullable;
import java.time.OffsetDateTime;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;


import java.util.*;
import jakarta.annotation.Generated;

/**
 * PublishTelemetryRequest
 */

@Generated(value = "org.openapitools.codegen.languages.SpringCodegen", date = "2026-12-01T14:36:58.160728300+03:30[Asia/Tehran]", comments = "Generator version: 7.11.0")
public class PublishTelemetryRequest {

  private UUID deviceId;

  private Double cpuPercent;

  public PublishTelemetryRequest() {
    super();
  }

  /**
   * Constructor with only required parameters
   */
  public PublishTelemetryRequest(UUID deviceId, Double cpuPercent) {
    this.deviceId = deviceId;
    this.cpuPercent = cpuPercent;
  }

  public PublishTelemetryRequest deviceId(UUID deviceId) {
    this.deviceId = deviceId;
    return this;
  }

  /**
   * Get deviceId
   * @return deviceId
   */
  @NotNull @Valid 
  @JsonProperty("deviceId")
  public UUID getDeviceId() {
    return deviceId;
  }

  public void setDeviceId(UUID deviceId) {
    this.deviceId = deviceId;
  }

  public PublishTelemetryRequest cpuPercent(Double cpuPercent) {
    this.cpuPercent = cpuPercent;
    return this;
  }

  /**
   * Get cpuPercent
   * minimum: 0
   * maximum: 100
   * @return cpuPercent
   */
  @NotNull @DecimalMin("0") @DecimalMax("100") 
  @JsonProperty("cpuPercent")
  public Double getCpuPercent() {
    return cpuPercent;
  }

  public void setCpuPercent(Double cpuPercent) {
    this.cpuPercent = cpuPercent;
  }

  @Override
  public boolean equals(Object o) {
    if (this == o) {
      return true;
    }
    if (o == null || getClass() != o.getClass()) {
      return false;
    }
    PublishTelemetryRequest publishTelemetryRequest = (PublishTelemetryRequest) o;
    return Objects.equals(this.deviceId, publishTelemetryRequest.deviceId) &&
        Objects.equals(this.cpuPercent, publishTelemetryRequest.cpuPercent);
  }

  @Override
  public int hashCode() {
    return Objects.hash(deviceId, cpuPercent);
  }

  @Override
  public String toString() {
    StringBuilder sb = new StringBuilder();
    sb.append("class PublishTelemetryRequest {\n");
    sb.append("    deviceId: ").append(toIndentedString(deviceId)).append("\n");
    sb.append("    cpuPercent: ").append(toIndentedString(cpuPercent)).append("\n");
    sb.append("}");
    return sb.toString();
  }

  /**
   * Convert the given object to string with each line indented by 4 spaces
   * (except the first line).
   */
  private String toIndentedString(Object o) {
    if (o == null) {
      return "null";
    }
    return o.toString().replace("\n", "\n    ");
  }
}

