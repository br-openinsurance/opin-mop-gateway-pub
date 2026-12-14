package br.com.opin.mopclient.gateway.interfaces.constants;

public final class HttpHeaderConstants {

    /** Header name for operation: GET, POST, PUT, DELETE */
    public static final String OPERATION = "operation";

    /** Header name for httpType: Request or Response. */
    public static final String HTTP_TYPE = "httpType";

    /** Header name for HTTP status code (required when httpType is Response). */
    public static final String STATUS_CODE = "statusCode";

    /** Header name for origin. */
    public static final String ORIGIN = "origin";

    /** Header name for clientSSId (receiver). Required on Fase 2/3; optional on Fase 1. */
    public static final String CLIENT_SS_ID = "clientSSId";

    /** Header name for serverASId (transmitter). Required on Fase 2/3; optional on Fase 1. */
    public static final String SERVER_AS_ID = "serverASId";

    /** Header name for path. */
    public static final String PATH = "path";

    /** Header name for additional headers map. */
    public static final String HEADERS = "headers";

    public static final String RESPONSE = "response";

    public static final String MOP_REPORTID = "X-Mop-Reportid";

    /** Required header: correlation ID supplied by the client for tracing (X-Correlation-Id). */
    public static final String CORRELATION_ID = "X-Correlation-Id";

    public static final String TIMESTAMP = "timestamp";

    /** Header name for traceOrigin (trace event origin, e.g. CLIENT). */
    public static final String TRACE_ORIGIN = "traceOrigin";

    /**
     * Consent identifier HTTP header ({@code consentId}).
     * Required on Fase 2/3 Response events with status 200–299 (except webhook exceptions).
     */
    public static final String CONSENT_ID = "consentId";

    /**
     * Instant of the interaction event as reported by the participant ({@code ISO 8601 / RFC 3339}).
     * Required HTTP header on every {@code POST /anonymize/data} event.
     */
    public static final String EVENT_TIMESTAMP = "eventTimestamp";

    /**
     * FAPI interaction identifier of the reported Open Insurance call ({@code x-fapi-interaction-id}).
     * Required HTTP header on every {@code POST /anonymize/data} event, Fase 1, 2 and 3.
     * The hyphenated name travels through proxies that drop headers with underscores.
     */
    public static final String FAPI_INTERACTION_ID = "x-fapi-interaction-id";

    /**
     * Optional base-URL prefix of the reported endpoint ({@code endpointUriPrefix}).
     * Absence does not invalidate the event. An invalid value discards it (HTTP 400).
     */
    public static final String ENDPOINT_URI_PREFIX = "endpointUriPrefix";

}
