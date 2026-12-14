package br.com.opin.mopclient.anonymization.interfaces.dto.message;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonPropertyOrder;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_EMPTY)
@JsonPropertyOrder({
        "correlationId", "mopReportId", "traceId", "path", "operation", "httpType", "statusCode",
        "clientSSId", "serverASId", "origin", "traceOrigin", "orgId", "consentId", "eventTimestamp"
})
public class TraceDTO {

    /** Correlation ID (required). Present only in the final JSON (MessageDTO), not in the API response. */
    @JsonProperty("correlationId")
    private String correlationId;

    @JsonProperty("mopReportId")
    private String mopReportId;

    @JsonProperty("traceId")
    private String traceId;

    @JsonProperty("path")
    private String path;

    @JsonProperty("operation")
    private String operation;

    @JsonProperty("httpType")
    private String httpType;

    @JsonProperty("statusCode")
    private String statusCode;

    @JsonProperty("clientSSId")
    private String clientSSId;

    @JsonProperty("serverASId")
    private String serverASId;

    @JsonProperty("origin")
    private String origin;

    /**
     * Origin of the trace event (e.g. CLIENT, SERVER). Optional; from header {@code traceOrigin}.
     */
    @JsonProperty("traceOrigin")
    private String traceOrigin;

    @JsonProperty("orgId")
    private String orgId;

    /**
     * Consent identifier linked to the transactional event (phases 2 and 3).
     */
    @JsonProperty("consentId")
    private String consentId;

    /**
     * Instant of the interaction event as reported by the participant ({@code ISO 8601 / RFC 3339}).
     * Original value is preserved; not replaced by gateway receive/process time.
     */
    @JsonProperty("eventTimestamp")
    private String eventTimestamp;
}
