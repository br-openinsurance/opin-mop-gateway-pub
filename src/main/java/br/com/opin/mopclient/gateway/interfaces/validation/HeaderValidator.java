package br.com.opin.mopclient.gateway.interfaces.validation;

import br.com.opin.mopclient.gateway.application.service.ConsentIdValidationService;
import br.com.opin.mopclient.gateway.interfaces.constants.HttpHeaderConstants;
import br.com.opin.mopclient.gateway.interfaces.dto.RequestHeadersDTO;
import br.com.opin.mopclient.gateway.interfaces.enums.HttpMethod;
import br.com.opin.mopclient.gateway.interfaces.enums.HttpType;
import br.com.opin.mopclient.anonymization.interfaces.dto.validation.Validation;
import br.com.opin.mopclient.shared.util.ConsentIdUrnFormat;
import br.com.opin.mopclient.shared.util.EndpointUriPrefixFormat;
import br.com.opin.mopclient.shared.util.EventTimestampFormat;
import br.com.opin.mopclient.validator.application.service.OpenApiCurrentSpecRegistry;
import br.com.opin.mopclient.validator.application.service.OpenInsurancePhase;
import br.com.opin.mopclient.validator.shared.util.OpenApiPathMatcher;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.Objects;

/**
 * Validates HTTP request headers for anonymization requests.
 * <p>
 * This component is responsible for validating all required headers
 * and ensuring they meet the business rules.
 */
@Component
public class HeaderValidator {

    private static final String CLIENT = "client";
    private static final String SERVER = "server";

    private static final int CORRELATION_ID_MIN_LENGTH = 1;
    private static final int STATUS_CODE_MIN = 100;
    private static final int STATUS_CODE_MAX = 599;

    private final ConsentIdValidationService consentIdValidationService;
    private final OpenApiCurrentSpecRegistry specRegistry;

    public HeaderValidator(
            ConsentIdValidationService consentIdValidationService,
            OpenApiCurrentSpecRegistry specRegistry) {
        this.consentIdValidationService = Objects.requireNonNull(
                consentIdValidationService, "ConsentIdValidationService cannot be null");
        this.specRegistry = Objects.requireNonNull(specRegistry, "OpenApiCurrentSpecRegistry cannot be null");
    }

    /**
     * Validates required headers for anonymization requests.
     * correlationId is independent and mandatory (informed by the user in header X-Correlation-Id).
     *
     * @param correlationId  Correlation ID from header X-Correlation-Id (required, non-empty, min 1 character)
     * @param origin         Origin header value (must be "client" or "server"; independent of httpType)
     * @param path           Path header value
     * @param operation      Operation header value (must be a valid HTTP method)
     * @param httpType         HTTP message type (required: Request or Response)
     * @param statusCode       HTTP status code (required when httpType is Response; optional when Request)
     * @param clientSSId     Client SS identifier; required on Fase 2/3 (optional on Fase 1)
     * @param serverASId     Server AS identifier; required on Fase 2/3 (optional on Fase 1)
     * @param consentId      Consent identifier (header {@code consentId}); required only for
     *                       Fase 2/3 Response with status 200–299 (except webhook exceptions)
     * @param eventTimestamp Interaction instant (required on every event; {@code ISO 8601 / RFC 3339})
     * @return ValidationResult with error message if validation fails
     */
    public ValidationResult validate(String correlationId, String origin, String path,
                                     String operation,
                                     String httpType, String statusCode,
                                     String clientSSId, String serverASId,
                                     String consentId, String eventTimestamp) {
        if (correlationId == null) {
            return ValidationResult.error("Header 'X-Correlation-Id' (correlationId) is required and must not be null");
        }
        if (!StringUtils.hasText(correlationId)) {
            return ValidationResult.error("Header 'X-Correlation-Id' (correlationId) must not be empty");
        }
        String trimmed = correlationId.trim();
        if (trimmed.length() < CORRELATION_ID_MIN_LENGTH) {
            return ValidationResult.error(
                    "Header 'X-Correlation-Id' (correlationId) must be at least " + CORRELATION_ID_MIN_LENGTH + " character(s)");
        }
        if (!StringUtils.hasText(origin)) {
            return ValidationResult.error("Header 'origin' must not be empty");
        }
        if (!CLIENT.equalsIgnoreCase(origin) && !SERVER.equalsIgnoreCase(origin)) {
            return ValidationResult.error("Header 'origin' must be either 'client' or 'server'");
        }
        if (!StringUtils.hasText(path)) {
            return ValidationResult.error("Header 'path' must not be empty");
        }
        ValidationResult pathFormatResult = validatePathHeaderFormat(path, operation);
        if (!pathFormatResult.isValid()) {
            return pathFormatResult;
        }
        ValidationResult mopPathResult = validateOpenInsuranceMopPath(path);
        if (!mopPathResult.isValid()) {
            return mopPathResult;
        }
        String normalizedOperation = operation != null ? operation.trim() : operation;
        if (!StringUtils.hasText(normalizedOperation)) {
            return ValidationResult.error("Header 'operation' must not be empty");
        }
        if (!HttpMethod.isValid(normalizedOperation)) {
            return ValidationResult.error(
                    String.format("Header 'operation' must be one of the following values: %s. Received: '%s'",
                            HttpMethod.getValidValues(), normalizedOperation));
        }
        if (!HttpType.isValid(httpType)) {
            String received = (httpType == null || httpType.isBlank()) ? "" : httpType.trim();
            return ValidationResult.error(
                    String.format("Header 'httpType' must be one of the following values: %s. Received: '%s'",
                            HttpType.getValidValues(), received));
        }
        if (HttpType.isResponse(httpType)) {
            if (!StringUtils.hasText(statusCode)) {
                return ValidationResult.error(
                        "Header 'statusCode' is required when 'httpType' is 'response'");
            }
            if (!isValidStatusCode(statusCode)) {
                return ValidationResult.error(
                        String.format(
                                "Header 'statusCode' must be a valid HTTP status code (%d-%d). Received: '%s'",
                                STATUS_CODE_MIN, STATUS_CODE_MAX, statusCode));
            }
        } else if (StringUtils.hasText(statusCode) && !isValidStatusCode(statusCode)) {
            return ValidationResult.error(
                    String.format(
                            "Header 'statusCode' must be a valid HTTP status code (%d-%d). Received: '%s'",
                            STATUS_CODE_MIN, STATUS_CODE_MAX, statusCode));
        }
        if (partyIdentifiersRequired(path)) {
            if (!StringUtils.hasText(clientSSId)) {
                return ValidationResult.error(
                        "Header 'clientSSId' is required for Fase 2/3 events and cannot be empty");
            }
            if (!StringUtils.hasText(serverASId)) {
                return ValidationResult.error(
                        "Header 'serverASId' is required for Fase 2/3 events and cannot be empty");
            }
        }
        if (StringUtils.hasText(consentId)) {
            if (!ConsentIdUrnFormat.isValid(consentId)) {
                return ValidationResult.error(
                        "Header 'consentId' must be a URN (RFC8141), e.g. " + ConsentIdUrnFormat.EXAMPLE
                                + ". Received: '" + consentId.trim() + "'");
            }
        } else if (consentIdRequired(path, httpType, statusCode)) {
            return ValidationResult.error("Header 'consentId' is required and cannot be empty");
        }
        if (!StringUtils.hasText(eventTimestamp)) {
            return ValidationResult.error("Header 'eventTimestamp' is required and cannot be empty");
        }
        if (!EventTimestampFormat.isValid(eventTimestamp)) {
            return ValidationResult.error(
                    "Header 'eventTimestamp' must match " + EventTimestampFormat.PATTERN
                            + " (example " + EventTimestampFormat.EXAMPLE + "). Received: '"
                            + eventTimestamp.trim() + "'");
        }
        return ValidationResult.success();
    }

    /**
     * {@code endpointUriPrefix} is optional. A present value that fails URI, pattern or minimum length
     * discards the event: HTTP 400, status {@code DISCARDED}, and the payload is not queued.
     */
    public ValidationResult validateEndpointUriPrefix(String endpointUriPrefix) {
        if (EndpointUriPrefixFormat.isValid(endpointUriPrefix)) {
            return ValidationResult.success();
        }
        Validation finding = Validation.builder()
                .code("INVALID_ENDPOINT_URI_PREFIX")
                .severity("ERROR")
                .attribute(EndpointUriPrefixFormat.HEADER)
                .violation(EndpointUriPrefixFormat.VIOLATION)
                .build();
        return ValidationResult.discarded(EndpointUriPrefixFormat.VIOLATION, finding);
    }

    /**
     * {@code x-fapi-interaction-id} is required on every event (Fase 1, 2 and 3), Request and Response.
     * A missing or blank value returns HTTP 400.
     */
    public ValidationResult validateFapiInteractionId(String fapiInteractionId) {
        if (!StringUtils.hasText(fapiInteractionId)) {
            return ValidationResult.error(
                    "Header '" + HttpHeaderConstants.FAPI_INTERACTION_ID + "' is required and cannot be empty");
        }
        return ValidationResult.success();
    }

    /**
     * {@code path} must not embed the HTTP verb; when present, it must match {@code operation}.
     */
    private static ValidationResult validatePathHeaderFormat(String path, String operation) {
        var embeddedMethod = OpenApiPathMatcher.extractLeadingHttpMethod(path);
        if (embeddedMethod.isEmpty()) {
            return ValidationResult.success();
        }
        String verb = embeddedMethod.get();
        String normalizedOperation = operation != null ? operation.trim() : "";
        if (!StringUtils.hasText(normalizedOperation)) {
            return ValidationResult.error(
                    "Header 'path' must not include the HTTP method ('" + verb + "'). "
                            + "Use header 'operation' for the verb and 'path' only for the resource path "
                            + "(e.g. path: /open-insurance/consents/v3/consents, operation: POST)");
        }
        if (!verb.equalsIgnoreCase(normalizedOperation)) {
            return ValidationResult.error(
                    "Header 'path' embeds HTTP method '" + verb + "' but header 'operation' is '"
                            + normalizedOperation + "'. Remove the verb from 'path' and keep only 'operation'.");
        }
        return ValidationResult.error(
                "Header 'path' must not include the HTTP method ('" + verb + "'). "
                        + "Send path: /open-insurance/consents/v3/consents and operation: " + verb);
    }

    /**
     * {@code path} must normalize to a full MOP path under {@code /open-insurance/}, not only {@code /consents}.
     */
    private static ValidationResult validateOpenInsuranceMopPath(String path) {
        String mopPath = OpenApiPathMatcher.extractOpenInsurancePath(path);
        if (mopPath != null && mopPath.startsWith(OpenApiPathMatcher.OPEN_INSURANCE_PREFIX)) {
            return ValidationResult.success();
        }
        String effective = mopPath != null ? mopPath : path.trim();
        return ValidationResult.error(
                "Header 'path' must be the full Open Insurance path starting with /open-insurance/ "
                        + "(e.g. /open-insurance/consents/v3/consents). "
                        + "Do not send only the operation segment such as /consents. "
                        + "Effective path after normalization: '" + effective + "'");
    }

    private boolean partyIdentifiersRequired(String path) {
        String mopPath = OpenApiPathMatcher.normalizePath(
                OpenApiPathMatcher.extractOpenInsurancePath(path));
        if (mopPath == null || mopPath.isBlank()) {
            return false;
        }
        OpenInsurancePhase phase = specRegistry.phaseForPath(mopPath);
        return phase != null && phase.isFase2Or3();
    }

    private boolean consentIdRequired(String path, String httpType, String statusCode) {
        RequestHeadersDTO headers = RequestHeadersDTO.builder()
                .path(path)
                .httpType(httpType)
                .statusCode(statusCode)
                .build();
        return consentIdValidationService.isApplicable(headers);
    }

    private static boolean isValidStatusCode(String statusCode) {
        if (!StringUtils.hasText(statusCode)) {
            return false;
        }
        try {
            int code = Integer.parseInt(statusCode.trim());
            return code >= STATUS_CODE_MIN && code <= STATUS_CODE_MAX;
        } catch (NumberFormatException ex) {
            return false;
        }
    }

    /**
     * Result of header validation.
     */
    public static class ValidationResult {
        private final boolean valid;
        private final boolean discarded;
        private final String errorMessage;
        private final Validation finding;

        private ValidationResult(boolean valid, boolean discarded, String errorMessage, Validation finding) {
            this.valid = valid;
            this.discarded = discarded;
            this.errorMessage = errorMessage;
            this.finding = finding;
        }

        public static ValidationResult success() {
            return new ValidationResult(true, false, null, null);
        }

        public static ValidationResult error(String errorMessage) {
            return new ValidationResult(false, false, errorMessage, null);
        }

        public static ValidationResult discarded(String errorMessage, Validation finding) {
            return new ValidationResult(false, true, errorMessage, finding);
        }

        public boolean isValid() {
            return valid;
        }

        public boolean isDiscarded() {
            return discarded;
        }

        public String getErrorMessage() {
            return errorMessage;
        }

        public Validation getFinding() {
            return finding;
        }
    }
}
