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
 * TelemetryAcceptedResponse
 */

@Generated(value = "org.openapitools.codegen.languages.SpringCodegen", date = "2026-12-01T14:36:58.160728300+03:30[Asia/Tehran]", comments = "Generator version: 7.11.0")
public class TelemetryAcceptedResponse {

  private UUID eventId;

  public TelemetryAcceptedResponse() {
    super();
  }

  /**
   * Constructor with only required parameters
   */
  public TelemetryAcceptedResponse(UUID eventId) {
    this.eventId = eventId;
  }

  public TelemetryAcceptedResponse eventId(UUID eventId) {
    this.eventId = eventId;
    return this;
  }

  /**
   * Get eventId
   * @return eventId
   */
  @NotNull @Valid 
  @JsonProperty("eventId")
  public UUID getEventId() {
    return eventId;
  }

  public void setEventId(UUID eventId) {
    this.eventId = eventId;
  }

  @Override
  public boolean equals(Object o) {
    if (this == o) {
      return true;
    }
    if (o == null || getClass() != o.getClass()) {
      return false;
    }
    TelemetryAcceptedResponse telemetryAcceptedResponse = (TelemetryAcceptedResponse) o;
    return Objects.equals(this.eventId, telemetryAcceptedResponse.eventId);
  }

  @Override
  public int hashCode() {
    return Objects.hash(eventId);
  }

  @Override
  public String toString() {
    StringBuilder sb = new StringBuilder();
    sb.append("class TelemetryAcceptedResponse {\n");
    sb.append("    eventId: ").append(toIndentedString(eventId)).append("\n");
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

