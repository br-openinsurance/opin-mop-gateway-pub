package br.com.opin.mopclient.gateway.interfaces.validation;

import br.com.opin.mopclient.gateway.application.service.ConsentIdValidationService;
import br.com.opin.mopclient.gateway.interfaces.dto.RequestHeadersDTO;
import br.com.opin.mopclient.gateway.interfaces.enums.HttpMethod;
import br.com.opin.mopclient.gateway.interfaces.enums.HttpType;
import br.com.opin.mopclient.validator.application.service.OpenApiCurrentSpecRegistry;
import br.com.opin.mopclient.validator.application.service.OpenInsurancePhase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("HeaderValidator Tests")
class HeaderValidatorTest {

    private static final String CLIENT_SS_ID = "RECEIVER A";
    private static final String SERVER_AS_ID = "TRANSMITTER B";
    private static final String HTTP_TYPE_REQUEST = "Request";
    private static final String HTTP_TYPE_RESPONSE = "Response";
    private static final String STATUS_CODE_OK = "200";

    @Mock
    private ConsentIdValidationService consentIdValidationService;

    @Mock
    private OpenApiCurrentSpecRegistry specRegistry;

    @InjectMocks
    private HeaderValidator headerValidator;

    private static final String VALID_CORRELATION_ID = "my-correlation-id-123";
    private static final String VALID_ORIGIN = "client";
    private static final String VALID_MOP_PATH = "/open-insurance/consents/v3/consents";
    private static final String PHASE_1_PATH = "/open-insurance/channels/v1/branches";
    private static final String VALID_CONSENT_ID = "urn:opin:consent-abc";
    private static final String VALID_EVENT_TIMESTAMP = "2026-11-03T15:42:33Z";

    @BeforeEach
    void stubConsentIdNotRequiredByDefault() {
        lenient().when(consentIdValidationService.isApplicable(any(RequestHeadersDTO.class))).thenReturn(false);
        lenient().when(specRegistry.phaseForPath(any())).thenReturn(OpenInsurancePhase.FASE_1);
    }

    private HeaderValidator.ValidationResult validate(
            String correlationId, String origin, String path, String operation,
            String httpType, String statusCode,
            String clientSSId, String serverASId) {
        return headerValidator.validate(
                correlationId, origin, path, operation, httpType, statusCode,
                clientSSId, serverASId, VALID_CONSENT_ID, VALID_EVENT_TIMESTAMP);
    }

    private HeaderValidator.ValidationResult validateDefaults(
            String correlationId, String origin, String path, String operation) {
        return validate(correlationId, origin, path, operation,
                HTTP_TYPE_REQUEST, null, CLIENT_SS_ID, SERVER_AS_ID);
    }

    @Test
    @DisplayName("Returns success when all headers are valid (including correlationId)")
    void shouldReturnSuccessWhenAllHeadersAreValid() {
        HeaderValidator.ValidationResult result = validateDefaults(
                VALID_CORRELATION_ID, VALID_ORIGIN, "/open-insurance/consents/v3/consents", "POST");
        assertTrue(result.isValid());
        assertNull(result.getErrorMessage());
    }

    @Test
    @DisplayName("Returns error when correlationId is null")
    void shouldReturnErrorWhenCorrelationIdIsNull() {
        HeaderValidator.ValidationResult result = validate(
                null, VALID_ORIGIN, "/open-insurance/consents/v3/consents", "POST",
                HTTP_TYPE_REQUEST, null, CLIENT_SS_ID, SERVER_AS_ID);
        assertFalse(result.isValid());
        assertTrue(result.getErrorMessage().contains("X-Correlation-Id"));
        assertTrue(result.getErrorMessage().contains("correlationId"));
    }

    @Test
    @DisplayName("Returns error when correlationId is empty")
    void shouldReturnErrorWhenCorrelationIdIsEmpty() {
        HeaderValidator.ValidationResult result = validateDefaults("", VALID_ORIGIN, "/open-insurance/consents/v3/consents", "POST");
        assertFalse(result.isValid());
        assertEquals("Header 'X-Correlation-Id' (correlationId) must not be empty", result.getErrorMessage());
    }

    @Test
    @DisplayName("Returns error when origin is empty")
    void shouldReturnErrorWhenOriginIsEmpty() {
        HeaderValidator.ValidationResult result = validateDefaults(VALID_CORRELATION_ID, "", "/open-insurance/consents/v3/consents", "POST");
        assertFalse(result.isValid());
        assertEquals("Header 'origin' must not be empty", result.getErrorMessage());
    }

    @Test
    @DisplayName("Returns error when origin is null")
    void shouldReturnErrorWhenOriginIsNull() {
        HeaderValidator.ValidationResult result = validateDefaults(VALID_CORRELATION_ID, null, "/open-insurance/consents/v3/consents", "POST");
        assertFalse(result.isValid());
        assertEquals("Header 'origin' must not be empty", result.getErrorMessage());
    }

    @Test
    @DisplayName("Returns error when origin is invalid (only client or server allowed)")
    void shouldReturnErrorWhenOriginIsInvalid() {
        HeaderValidator.ValidationResult result = validateDefaults(
                VALID_CORRELATION_ID, "INVALID_ORIGIN", "/open-insurance/consents/v3/consents", "POST");
        assertFalse(result.isValid());
        assertEquals("Header 'origin' must be either 'client' or 'server'", result.getErrorMessage());
    }

    @Test
    @DisplayName("Accepts client and server origins with any Request/Response httpType (case-insensitive)")
    void shouldAcceptValidOrigins() {
        assertTrue(validate(
                VALID_CORRELATION_ID, "client", "/open-insurance/consents/v3/consents", "POST",
                HTTP_TYPE_REQUEST, null, CLIENT_SS_ID, SERVER_AS_ID).isValid());
        assertTrue(validate(
                VALID_CORRELATION_ID, "Client", "/open-insurance/consents/v3/consents", "POST",
                "request", null, CLIENT_SS_ID, SERVER_AS_ID).isValid());
        assertTrue(validate(
                VALID_CORRELATION_ID, "server", "/open-insurance/consents/v3/consents", "POST",
                HTTP_TYPE_RESPONSE, STATUS_CODE_OK, CLIENT_SS_ID, SERVER_AS_ID).isValid());
        assertTrue(validate(
                VALID_CORRELATION_ID, "SERVER", "/open-insurance/consents/v3/consents", "POST",
                "response", "201", CLIENT_SS_ID, SERVER_AS_ID).isValid());
        assertTrue(validate(
                VALID_CORRELATION_ID, "server", "/open-insurance/consents/v3/consents", "POST",
                HTTP_TYPE_REQUEST, null, CLIENT_SS_ID, SERVER_AS_ID).isValid());
        assertTrue(validate(
                VALID_CORRELATION_ID, "client", "/open-insurance/consents/v3/consents", "POST",
                HTTP_TYPE_RESPONSE, STATUS_CODE_OK, CLIENT_SS_ID, SERVER_AS_ID).isValid());
    }

    @Test
    @DisplayName("Returns error when path is empty")
    void shouldReturnErrorWhenPathIsEmpty() {
        HeaderValidator.ValidationResult result = validateDefaults(VALID_CORRELATION_ID, VALID_ORIGIN, "", "POST");
        assertFalse(result.isValid());
        assertEquals("Header 'path' must not be empty", result.getErrorMessage());
    }

    @Test
    @DisplayName("Returns error when operation is empty")
    void shouldReturnErrorWhenOperationIsEmpty() {
        HeaderValidator.ValidationResult result = validateDefaults(VALID_CORRELATION_ID, VALID_ORIGIN, "/open-insurance/consents/v3/consents", "");
        assertFalse(result.isValid());
        assertEquals("Header 'operation' must not be empty", result.getErrorMessage());
    }

    @Test
    @DisplayName("Returns error when operation is null")
    void shouldReturnErrorWhenOperationIsNull() {
        HeaderValidator.ValidationResult result = validateDefaults(VALID_CORRELATION_ID, VALID_ORIGIN, "/open-insurance/consents/v3/consents", null);
        assertFalse(result.isValid());
        assertEquals("Header 'operation' must not be empty", result.getErrorMessage());
    }

    @Test
    @DisplayName("Returns error when operation is invalid")
    void shouldReturnErrorWhenOperationIsInvalid() {
        HeaderValidator.ValidationResult result = validateDefaults(
                VALID_CORRELATION_ID, VALID_ORIGIN, "/open-insurance/consents/v3/consents", "INVALID_METHOD");
        assertFalse(result.isValid());
        assertTrue(result.getErrorMessage().contains("Header 'operation' must be one of the following values"));
        assertTrue(result.getErrorMessage().contains("INVALID_METHOD"));
        assertTrue(result.getErrorMessage().contains(HttpMethod.getValidValues()));
    }

    @Test
    @DisplayName("Accepts all valid HTTP methods (case-insensitive)")
    void shouldAcceptAllValidHttpMethods() {
        String[] validMethods = {"GET", "POST", "PUT", "PATCH", "DELETE", "HEAD", "OPTIONS", "TRACE", "get", "Post"};
        for (String method : validMethods) {
            HeaderValidator.ValidationResult result = validateDefaults(VALID_CORRELATION_ID, VALID_ORIGIN, "/open-insurance/consents/v3/consents", method);
            assertTrue(result.isValid(), "Method " + method + " should be valid");
        }
    }

    @Test
    @DisplayName("Returns error when httpType is missing or blank")
    void shouldReturnErrorWhenHttpTypeIsMissing() {
        HeaderValidator.ValidationResult result = validate(
                VALID_CORRELATION_ID, VALID_ORIGIN, "/open-insurance/consents/v3/consents", "POST",
                null, null, CLIENT_SS_ID, SERVER_AS_ID);
        assertFalse(result.isValid());
        assertEquals(
                "Header 'httpType' must be one of the following values: request, response. Received: ''",
                result.getErrorMessage());

        result = validate(
                VALID_CORRELATION_ID, VALID_ORIGIN, "/open-insurance/consents/v3/consents", "POST",
                "", null, CLIENT_SS_ID, SERVER_AS_ID);
        assertFalse(result.isValid());
        assertEquals(
                "Header 'httpType' must be one of the following values: request, response. Received: ''",
                result.getErrorMessage());
    }

    @Test
    @DisplayName("Returns error when httpType is invalid")
    void shouldReturnErrorWhenHttpTypeIsInvalid() {
        HeaderValidator.ValidationResult result = validate(
                VALID_CORRELATION_ID, VALID_ORIGIN, "/open-insurance/consents/v3/consents", "POST",
                "INVALID", null, CLIENT_SS_ID, SERVER_AS_ID);
        assertFalse(result.isValid());
        assertTrue(result.getErrorMessage().contains("Header 'httpType' must be one of the following values"));
        assertTrue(result.getErrorMessage().contains(HttpType.getValidValues()));
    }

    @Test
    @DisplayName("Accepts Request and Response httpType when consistent with origin (case-insensitive)")
    void shouldAcceptValidHttpTypeValues() {
        assertTrue(validate(
                VALID_CORRELATION_ID, VALID_ORIGIN, "/open-insurance/consents/v3/consents", "POST",
                "Request", null, CLIENT_SS_ID, SERVER_AS_ID).isValid());
        assertTrue(validate(
                VALID_CORRELATION_ID, VALID_ORIGIN, "/open-insurance/consents/v3/consents", "POST",
                "request", null, CLIENT_SS_ID, SERVER_AS_ID).isValid());
        assertTrue(validate(
                VALID_CORRELATION_ID, "server", "/open-insurance/consents/v3/consents", "POST",
                "Response", STATUS_CODE_OK, CLIENT_SS_ID, SERVER_AS_ID).isValid());
        assertTrue(validate(
                VALID_CORRELATION_ID, "server", "/open-insurance/consents/v3/consents", "POST",
                "response", "404", CLIENT_SS_ID, SERVER_AS_ID).isValid());
    }

    @Test
    @DisplayName("Accepts origin client with httpType Response when statusCode is present")
    void shouldAcceptClientOriginWithResponseHttpType() {
        HeaderValidator.ValidationResult result = validate(
                VALID_CORRELATION_ID, VALID_ORIGIN, "/open-insurance/consents/v3/consents", "POST",
                HTTP_TYPE_RESPONSE, STATUS_CODE_OK, CLIENT_SS_ID, SERVER_AS_ID);
        assertTrue(result.isValid());
    }

    @Test
    @DisplayName("Accepts origin server with httpType Request")
    void shouldAcceptServerOriginWithRequestHttpType() {
        HeaderValidator.ValidationResult result = validate(
                VALID_CORRELATION_ID, "server", "/open-insurance/consents/v3/consents", "POST",
                HTTP_TYPE_REQUEST, null, CLIENT_SS_ID, SERVER_AS_ID);
        assertTrue(result.isValid());
    }

    @Test
    @DisplayName("Returns error when httpType is Response and statusCode is missing")
    void shouldReturnErrorWhenResponseHasNoStatusCode() {
        HeaderValidator.ValidationResult result = validate(
                VALID_CORRELATION_ID, "server", "/open-insurance/consents/v3/consents", "POST",
                HTTP_TYPE_RESPONSE, null, CLIENT_SS_ID, SERVER_AS_ID);
        assertFalse(result.isValid());
        assertEquals("Header 'statusCode' is required when 'httpType' is 'response'", result.getErrorMessage());
    }

    @Test
    @DisplayName("Returns error when httpType is Response and statusCode is invalid")
    void shouldReturnErrorWhenResponseStatusCodeIsInvalid() {
        HeaderValidator.ValidationResult result = validate(
                VALID_CORRELATION_ID, "server", "/open-insurance/consents/v3/consents", "POST",
                HTTP_TYPE_RESPONSE, "abc", CLIENT_SS_ID, SERVER_AS_ID);
        assertFalse(result.isValid());
        assertTrue(result.getErrorMessage().contains("Header 'statusCode' must be a valid HTTP status code"));
    }

    @Test
    @DisplayName("Returns success when httpType is Request and statusCode is absent")
    void shouldReturnSuccessWhenRequestHasNoStatusCode() {
        assertTrue(validate(
                VALID_CORRELATION_ID, VALID_ORIGIN, "/open-insurance/consents/v3/consents", "POST",
                HTTP_TYPE_REQUEST, null, CLIENT_SS_ID, SERVER_AS_ID).isValid());
    }

    @Test
    @DisplayName("Returns error when httpType is Request and optional statusCode is invalid")
    void shouldReturnErrorWhenRequestStatusCodeIsInvalid() {
        HeaderValidator.ValidationResult result = validate(
                VALID_CORRELATION_ID, VALID_ORIGIN, "/open-insurance/consents/v3/consents", "POST",
                HTTP_TYPE_REQUEST, "abc", CLIENT_SS_ID, SERVER_AS_ID);
        assertFalse(result.isValid());
        assertTrue(result.getErrorMessage().contains("Header 'statusCode' must be a valid HTTP status code"));
    }

    @Test
    @DisplayName("Returns error when path is only operation segment without open-insurance prefix")
    void shouldReturnErrorWhenPathIsOnlyOperationSegment() {
        HeaderValidator.ValidationResult result = validate(
                VALID_CORRELATION_ID, VALID_ORIGIN, "/consents", "POST",
                HTTP_TYPE_REQUEST, null, CLIENT_SS_ID, SERVER_AS_ID);
        assertFalse(result.isValid());
        assertTrue(result.getErrorMessage().contains("full Open Insurance path"));
        assertTrue(result.getErrorMessage().contains("/consents"));
    }

    @Test
    @DisplayName("Returns error when path embeds HTTP method")
    void shouldReturnErrorWhenPathEmbedsHttpMethod() {
        HeaderValidator.ValidationResult result = validate(
                VALID_CORRELATION_ID, VALID_ORIGIN,
                "POST https://api.seguro.com.br/open-insurance/consents/v3/consents",
                "POST", HTTP_TYPE_REQUEST, null, CLIENT_SS_ID, SERVER_AS_ID);
        assertFalse(result.isValid());
        assertTrue(result.getErrorMessage().contains("Header 'path' must not include the HTTP method"));
    }

    @Test
    @DisplayName("Returns error when path embeds HTTP method different from operation")
    void shouldReturnErrorWhenPathMethodDiffersFromOperation() {
        HeaderValidator.ValidationResult result = validate(
                VALID_CORRELATION_ID, VALID_ORIGIN,
                "POST https://api.seguro.com.br/open-insurance/consents/v3/consents",
                "GET", HTTP_TYPE_REQUEST, null, CLIENT_SS_ID, SERVER_AS_ID);
        assertFalse(result.isValid());
        assertTrue(result.getErrorMessage().contains("embeds HTTP method 'POST'"));
        assertTrue(result.getErrorMessage().contains("operation' is 'GET'"));
    }

    @Test
    @DisplayName("Fase 1 — clientSSId and serverASId may be omitted")
    void shouldReturnSuccessWhenPartyHeadersAreOptionalOnPhase1() {
        assertTrue(validate(
                VALID_CORRELATION_ID, VALID_ORIGIN, PHASE_1_PATH, "GET",
                HTTP_TYPE_REQUEST, null, null, SERVER_AS_ID).isValid());
        assertTrue(validate(
                VALID_CORRELATION_ID, VALID_ORIGIN, PHASE_1_PATH, "GET",
                HTTP_TYPE_REQUEST, null, CLIENT_SS_ID, null).isValid());
        assertTrue(validate(
                VALID_CORRELATION_ID, VALID_ORIGIN, PHASE_1_PATH, "GET",
                HTTP_TYPE_REQUEST, null, null, null).isValid());
        assertTrue(validate(
                VALID_CORRELATION_ID, VALID_ORIGIN, PHASE_1_PATH, "GET",
                HTTP_TYPE_REQUEST, null, "", "").isValid());
        assertTrue(validate(
                VALID_CORRELATION_ID, VALID_ORIGIN, PHASE_1_PATH, "GET",
                HTTP_TYPE_REQUEST, null, "   ", "  ").isValid());
    }

    @Test
    @DisplayName("Fase 2/3 — returns error when serverASId is missing")
    void shouldReturnErrorWhenServerAsIdIsMissingOnPhase2() {
        when(specRegistry.phaseForPath(any())).thenReturn(OpenInsurancePhase.FASE_2);

        HeaderValidator.ValidationResult result = validate(
                VALID_CORRELATION_ID, VALID_ORIGIN, "/open-insurance/insurance-auto/v2/insurance-auto", "GET",
                HTTP_TYPE_REQUEST, null, CLIENT_SS_ID, null);
        assertFalse(result.isValid());
        assertEquals("Header 'serverASId' is required for Fase 2/3 events and cannot be empty",
                result.getErrorMessage());
    }

    @Test
    @DisplayName("Fase 2/3 — returns error when clientSSId is missing")
    void shouldReturnErrorWhenClientSsIdIsMissingOnPhase2() {
        when(specRegistry.phaseForPath(any())).thenReturn(OpenInsurancePhase.FASE_2);

        HeaderValidator.ValidationResult result = validate(
                VALID_CORRELATION_ID, VALID_ORIGIN, "/open-insurance/insurance-auto/v2/insurance-auto", "GET",
                HTTP_TYPE_REQUEST, null, null, SERVER_AS_ID);
        assertFalse(result.isValid());
        assertEquals("Header 'clientSSId' is required for Fase 2/3 events and cannot be empty",
                result.getErrorMessage());
    }

    @Test
    @DisplayName("Fase 2/3 — accepts Request when clientSSId and serverASId are present")
    void shouldAcceptPartyHeadersOnPhase2Request() {
        when(specRegistry.phaseForPath(any())).thenReturn(OpenInsurancePhase.FASE_2);

        HeaderValidator.ValidationResult result = validate(
                VALID_CORRELATION_ID, VALID_ORIGIN, "/open-insurance/insurance-auto/v2/insurance-auto", "GET",
                HTTP_TYPE_REQUEST, null, CLIENT_SS_ID, SERVER_AS_ID);
        assertTrue(result.isValid());
    }

    @Test
    @DisplayName("Returns error when consentId is missing on Fase 2/3 Response 2xx")
    void shouldReturnErrorWhenConsentIdIsMissingOnApplicableResponse() {
        when(consentIdValidationService.isApplicable(any(RequestHeadersDTO.class))).thenReturn(true);

        HeaderValidator.ValidationResult result = headerValidator.validate(
                VALID_CORRELATION_ID, VALID_ORIGIN, VALID_MOP_PATH, "POST",
                HTTP_TYPE_RESPONSE, STATUS_CODE_OK, CLIENT_SS_ID, SERVER_AS_ID, null, VALID_EVENT_TIMESTAMP);
        assertFalse(result.isValid());
        assertEquals("Header 'consentId' is required and cannot be empty", result.getErrorMessage());

        result = headerValidator.validate(
                VALID_CORRELATION_ID, VALID_ORIGIN, VALID_MOP_PATH, "POST",
                HTTP_TYPE_RESPONSE, STATUS_CODE_OK, CLIENT_SS_ID, SERVER_AS_ID, "  ", VALID_EVENT_TIMESTAMP);
        assertFalse(result.isValid());
        assertEquals("Header 'consentId' is required and cannot be empty", result.getErrorMessage());
    }

    @Test
    @DisplayName("Allows omitting consentId on Request (e.g. POST consents before the URN exists)")
    void shouldAcceptMissingConsentIdOnRequest() {
        HeaderValidator.ValidationResult result = headerValidator.validate(
                VALID_CORRELATION_ID, VALID_ORIGIN, VALID_MOP_PATH, "POST",
                HTTP_TYPE_REQUEST, null, CLIENT_SS_ID, SERVER_AS_ID, null, VALID_EVENT_TIMESTAMP);
        assertTrue(result.isValid());
    }

    @Test
    @DisplayName("Allows omitting consentId on Fase 2/3 Response outside 2xx")
    void shouldAcceptMissingConsentIdOnErrorResponse() {
        HeaderValidator.ValidationResult result = headerValidator.validate(
                VALID_CORRELATION_ID, VALID_ORIGIN, VALID_MOP_PATH, "POST",
                HTTP_TYPE_RESPONSE, "422", CLIENT_SS_ID, SERVER_AS_ID, null, VALID_EVENT_TIMESTAMP);
        assertTrue(result.isValid());
    }

    @Test
    @DisplayName("Returns error when consentId is not a URN")
    void shouldReturnErrorWhenConsentIdIsNotUrn() {
        HeaderValidator.ValidationResult result = headerValidator.validate(
                VALID_CORRELATION_ID, VALID_ORIGIN, VALID_MOP_PATH, "POST",
                HTTP_TYPE_REQUEST, null, CLIENT_SS_ID, SERVER_AS_ID, "C1DD93123", VALID_EVENT_TIMESTAMP);
        assertFalse(result.isValid());
        assertTrue(result.getErrorMessage().contains("Header 'consentId' must be a URN"));
        assertTrue(result.getErrorMessage().contains("C1DD93123"));
    }

    @Test
    @DisplayName("Returns error when eventTimestamp is missing or blank")
    void shouldReturnErrorWhenEventTimestampIsMissing() {
        HeaderValidator.ValidationResult result = headerValidator.validate(
                VALID_CORRELATION_ID, VALID_ORIGIN, VALID_MOP_PATH, "POST",
                HTTP_TYPE_REQUEST, null, CLIENT_SS_ID, SERVER_AS_ID, VALID_CONSENT_ID, null);
        assertFalse(result.isValid());
        assertEquals("Header 'eventTimestamp' is required and cannot be empty", result.getErrorMessage());
    }

    @Test
    @DisplayName("Returns error when eventTimestamp format is invalid")
    void shouldReturnErrorWhenEventTimestampIsInvalid() {
        HeaderValidator.ValidationResult result = headerValidator.validate(
                VALID_CORRELATION_ID, VALID_ORIGIN, VALID_MOP_PATH, "POST",
                HTTP_TYPE_REQUEST, null, CLIENT_SS_ID, SERVER_AS_ID, VALID_CONSENT_ID, "2026-11-03T15:42:33");
        assertFalse(result.isValid());
        assertTrue(result.getErrorMessage().contains("Header 'eventTimestamp' must match"));
        assertTrue(result.getErrorMessage().contains("2026-11-03T15:42:33"));
    }

    @Test
    @DisplayName("Fase 1 — consentId may be omitted")
    void shouldAcceptMissingConsentIdOnPhase1() {
        HeaderValidator.ValidationResult result = headerValidator.validate(
                VALID_CORRELATION_ID, VALID_ORIGIN, PHASE_1_PATH, "GET",
                HTTP_TYPE_REQUEST, null, CLIENT_SS_ID, SERVER_AS_ID, null, VALID_EVENT_TIMESTAMP);

        assertTrue(result.isValid());
        assertNull(result.getErrorMessage());
    }

    @Test
    @DisplayName("Fase 1 — blank consentId is accepted")
    void shouldAcceptBlankConsentIdOnPhase1() {
        HeaderValidator.ValidationResult result = headerValidator.validate(
                VALID_CORRELATION_ID, VALID_ORIGIN, PHASE_1_PATH, "GET",
                HTTP_TYPE_RESPONSE, STATUS_CODE_OK, CLIENT_SS_ID, SERVER_AS_ID, "  ", VALID_EVENT_TIMESTAMP);

        assertTrue(result.isValid());
    }

    @Test
    @DisplayName("Fase 1 — eventTimestamp remains required")
    void shouldRejectMissingEventTimestampOnPhase1() {
        HeaderValidator.ValidationResult result = headerValidator.validate(
                VALID_CORRELATION_ID, VALID_ORIGIN, PHASE_1_PATH, "GET",
                HTTP_TYPE_REQUEST, null, CLIENT_SS_ID, SERVER_AS_ID, null, null);

        assertFalse(result.isValid());
        assertEquals("Header 'eventTimestamp' is required and cannot be empty", result.getErrorMessage());
    }

    @Test
    @DisplayName("Fase 1 — present consentId must still be a URN")
    void shouldRejectInvalidConsentIdOnPhase1WhenPresent() {
        HeaderValidator.ValidationResult result = headerValidator.validate(
                VALID_CORRELATION_ID, VALID_ORIGIN, PHASE_1_PATH, "GET",
                HTTP_TYPE_REQUEST, null, CLIENT_SS_ID, SERVER_AS_ID, "not-a-urn", VALID_EVENT_TIMESTAMP);

        assertFalse(result.isValid());
        assertTrue(result.getErrorMessage().contains("Header 'consentId' must be a URN"));
    }

    @Test
    @DisplayName("Fase 1 — present eventTimestamp must still be ISO 8601 / RFC 3339")
    void shouldRejectInvalidEventTimestampOnPhase1WhenPresent() {
        HeaderValidator.ValidationResult result = headerValidator.validate(
                VALID_CORRELATION_ID, VALID_ORIGIN, PHASE_1_PATH, "GET",
                HTTP_TYPE_REQUEST, null, CLIENT_SS_ID, SERVER_AS_ID, VALID_CONSENT_ID, "2026-11-03T15:42:33");

        assertFalse(result.isValid());
        assertTrue(result.getErrorMessage().contains("Header 'eventTimestamp' must match"));
    }

    @Test
    @DisplayName("Fase 1 — valid consentId and eventTimestamp are accepted when sent")
    void shouldAcceptValidOptionalHeadersOnPhase1() {
        HeaderValidator.ValidationResult result = headerValidator.validate(
                VALID_CORRELATION_ID, VALID_ORIGIN, PHASE_1_PATH, "GET",
                HTTP_TYPE_REQUEST, null, CLIENT_SS_ID, SERVER_AS_ID,
                VALID_CONSENT_ID, VALID_EVENT_TIMESTAMP);

        assertTrue(result.isValid());
    }

    @Test
    @DisplayName("endpointUriPrefix absent is valid")
    void shouldAcceptMissingEndpointUriPrefix() {
        HeaderValidator.ValidationResult result = headerValidator.validateEndpointUriPrefix(null);
        assertTrue(result.isValid());
        assertFalse(result.isDiscarded());
    }

    @Test
    @DisplayName("endpointUriPrefix valid URI is accepted")
    void shouldAcceptValidEndpointUriPrefix() {
        HeaderValidator.ValidationResult result =
                headerValidator.validateEndpointUriPrefix("https://api.organizacao.com.br");
        assertTrue(result.isValid());
    }

    @Test
    @DisplayName("endpointUriPrefix invalid value is discarded")
    void shouldDiscardInvalidEndpointUriPrefix() {
        HeaderValidator.ValidationResult result = headerValidator.validateEndpointUriPrefix("nao-e-uri");
        assertFalse(result.isValid());
        assertTrue(result.isDiscarded());
        assertEquals("endpointUriPrefix", result.getFinding().getAttribute());
        assertEquals("INVALID_ENDPOINT_URI_PREFIX", result.getFinding().getCode());
    }

    @Test
    @DisplayName("x-fapi-interaction-id present is valid")
    void shouldAcceptFapiInteractionId() {
        assertTrue(headerValidator.validateFapiInteractionId("550e8400-e29b-41d4-a716-446655440000").isValid());
    }

    @Test
    @DisplayName("x-fapi-interaction-id missing or blank returns error on every phase")
    void shouldRejectMissingFapiInteractionId() {
        for (String value : new String[] {null, "", "   "}) {
            HeaderValidator.ValidationResult result = headerValidator.validateFapiInteractionId(value);
            assertFalse(result.isValid());
            assertFalse(result.isDiscarded());
            assertEquals(
                    "Header 'x-fapi-interaction-id' is required and cannot be empty",
                    result.getErrorMessage());
        }
    }
}
