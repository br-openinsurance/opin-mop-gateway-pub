package br.com.opin.mopclient.gateway.application.service;

import br.com.opin.mopclient.anonymization.interfaces.dto.validation.Validation;
import br.com.opin.mopclient.gateway.interfaces.dto.RequestHeadersDTO;
import br.com.opin.mopclient.gateway.interfaces.enums.HttpType;
import br.com.opin.mopclient.validator.application.service.OpenApiCurrentSpecRegistry;
import br.com.opin.mopclient.validator.application.service.OpenInsurancePhase;
import br.com.opin.mopclient.validator.shared.util.OpenApiPathMatcher;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.Objects;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Business rules for header {@code consentId} on transactional MOP events (RN01–RN04).
 * <p>
 * Mandatory only for phase 2/3 Response events with HTTP status 200–299, excluding the
 * dynamic-fields API and the webhook exceptions.
 * Missing values do not abort the request; they are recorded as validations (inconsistencies).
 */
@Service
public class ConsentIdValidationService {

    private static final Logger LOGGER = LoggerFactory.getLogger(ConsentIdValidationService.class);

    public static final String CODE_MISSING_CONSENT_ID = "MISSING_CONSENT_ID";
    public static final String ATTRIBUTE_CONSENT_ID = "consentId";
    public static final String SEVERITY_ERROR = "ERROR";

    /**
     * RN03: {@code /open-insurance/webhook/vN/products-services/} or {@code .../dynamic-fields/}
     * (wiki cites v1; the same endpoints on v2/v3 keep the exception).
     */
    private static final Pattern WEBHOOK_EXCEPTION_PREFIX = Pattern.compile(
            "(?i)^/open-insurance/webhook/v\\d+/(products-services|dynamic-fields)/");
    private static final String WEBHOOK_SUFFIX_CAPITALIZATION = "/capitalization-title";
    private static final String WEBHOOK_SUFFIX_DAMAGE_PERSON = "/damage-and-person";

    private final OpenApiCurrentSpecRegistry specRegistry;

    public ConsentIdValidationService(OpenApiCurrentSpecRegistry specRegistry) {
        this.specRegistry = Objects.requireNonNull(specRegistry, "OpenApiCurrentSpecRegistry cannot be null");
    }

    /**
     * @return inconsistency validation when RN01–RN03 apply and consentId is blank; empty otherwise
     */
    public Optional<Validation> validate(RequestHeadersDTO headers) {
        if (headers == null || !isApplicable(headers)) {
            return Optional.empty();
        }
        if (StringUtils.hasText(headers.getConsentId())) {
            return Optional.empty();
        }

        String participant = resolveParticipant(headers);
        String correlationId = headers.getCorrelationId();
        String path = headers.getPath();
        LOGGER.warn(
                "ConsentId inconsistency | participant={} | correlationId={} | origin={} | httpType={} | statusCode={} | path={}",
                participant,
                correlationId,
                headers.getOrigin(),
                headers.getHttpType(),
                headers.getStatusCode(),
                path);

        return Optional.of(Validation.builder()
                .code(CODE_MISSING_CONSENT_ID)
                .severity(SEVERITY_ERROR)
                .attribute(ATTRIBUTE_CONSENT_ID)
                .violation(
                        "The field consentId is required for phase 2/3 Response events with statusCode 200-299 "
                                + "(except webhook exceptions). Participant=" + participant
                                + ", correlationId=" + (correlationId != null ? correlationId : "")
                                + ", path=" + (path != null ? path : ""))
                .build());
    }

    /**
     * RN01 + RN02 + RN03 applicability.
     */
    public boolean isApplicable(RequestHeadersDTO headers) {
        if (!HttpType.isResponse(headers.getHttpType())) {
            return false;
        }
        if (!isSuccessStatusCode(headers.getStatusCode())) {
            return false;
        }
        String mopPath = OpenApiPathMatcher.normalizePath(
                OpenApiPathMatcher.extractOpenInsurancePath(headers.getPath()));
        if (mopPath == null || mopPath.isBlank() || !mopPath.startsWith(OpenApiPathMatcher.OPEN_INSURANCE_PREFIX)) {
            return false;
        }
        if (isWebhookException(mopPath) || isDynamicFieldsApi(mopPath)) {
            return false;
        }
        OpenInsurancePhase phase = specRegistry.phaseForPath(mopPath);
        return phase == OpenInsurancePhase.FASE_2
                || phase == OpenInsurancePhase.FASE_3
                || phase == OpenInsurancePhase.FASE_2_AND_3;
    }

    static boolean isSuccessStatusCode(String statusCode) {
        if (!StringUtils.hasText(statusCode)) {
            return false;
        }
        try {
            int code = Integer.parseInt(statusCode.trim());
            return code >= 200 && code <= 299;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    /**
     * API Dynamic Fields ({@code /open-insurance/dynamic-fields/vN/...}) has no consent.
     * Response 2xx does not require header {@code consentId}.
     */
    static boolean isDynamicFieldsApi(String normalizedMopPath) {
        return normalizedMopPath != null
                && normalizedMopPath.regionMatches(true, 0, "/open-insurance/dynamic-fields/", 0,
                "/open-insurance/dynamic-fields/".length());
    }

    /**
     * RN03 — both prefix and suffix must match.
     */
    static boolean isWebhookException(String normalizedMopPath) {
        if (normalizedMopPath == null || normalizedMopPath.isBlank()) {
            return false;
        }
        boolean prefixOk = WEBHOOK_EXCEPTION_PREFIX.matcher(normalizedMopPath).find();
        boolean suffixOk = normalizedMopPath.endsWith(WEBHOOK_SUFFIX_CAPITALIZATION)
                || normalizedMopPath.endsWith(WEBHOOK_SUFFIX_DAMAGE_PERSON);
        return prefixOk && suffixOk;
    }

    private static String resolveParticipant(RequestHeadersDTO headers) {
        if (StringUtils.hasText(headers.getClientSSId())) {
            return headers.getClientSSId().trim();
        }
        if (StringUtils.hasText(headers.getServerASId())) {
            return headers.getServerASId().trim();
        }
        if (StringUtils.hasText(headers.getOrigin())) {
            return headers.getOrigin().trim();
        }
        return "unknown";
    }
}
