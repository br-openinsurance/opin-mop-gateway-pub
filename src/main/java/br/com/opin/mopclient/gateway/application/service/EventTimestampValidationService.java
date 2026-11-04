package br.com.opin.mopclient.gateway.application.service;

import br.com.opin.mopclient.anonymization.interfaces.dto.validation.Validation;
import br.com.opin.mopclient.gateway.interfaces.dto.RequestHeadersDTO;
import br.com.opin.mopclient.shared.util.EventTimestampFormat;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.Optional;

/**
 * CA12–CA14: {@code eventTimestamp} is mandatory on every interaction event (CLIENT or SERVER).
 * Missing, blank or invalid format is recorded as an inconsistency and does not abort HTTP processing.
 */
@Service
public class EventTimestampValidationService {

    private static final Logger LOGGER = LoggerFactory.getLogger(EventTimestampValidationService.class);

    public static final String CODE_MISSING = "MISSING_EVENT_TIMESTAMP";
    public static final String CODE_INVALID = "INVALID_EVENT_TIMESTAMP";
    public static final String ATTRIBUTE = "eventTimestamp";
    public static final String SEVERITY_ERROR = "ERROR";

    public Optional<Validation> validate(RequestHeadersDTO headers) {
        if (headers == null) {
            return Optional.of(missing("unknown", null, null));
        }
        String value = headers.getEventTimestamp();
        String participant = resolveParticipant(headers);
        String correlationId = headers.getCorrelationId();
        String origin = headers.getOrigin();
        if (!StringUtils.hasText(value)) {
            LOGGER.warn(
                    "eventTimestamp inconsistency (missing) | participant={} | correlationId={} | origin={}",
                    participant,
                    correlationId,
                    origin);
            return Optional.of(missing(participant, correlationId, origin));
        }
        if (!EventTimestampFormat.isValid(value)) {
            LOGGER.warn(
                    "eventTimestamp inconsistency (invalid) | participant={} | correlationId={} | origin={} | value={}",
                    participant,
                    correlationId,
                    origin,
                    value);
            return Optional.of(invalid(participant, correlationId, origin, value));
        }
        return Optional.empty();
    }

    private static Validation missing(String participant, String correlationId, String origin) {
        return Validation.builder()
                .code(CODE_MISSING)
                .severity(SEVERITY_ERROR)
                .attribute(ATTRIBUTE)
                .violation(
                        "The field eventTimestamp is required on interaction events (CLIENT or SERVER). "
                                + "Participant=" + nullToEmpty(participant)
                                + ", correlationId=" + nullToEmpty(correlationId)
                                + ", origin=" + nullToEmpty(origin))
                .build();
    }

    private static Validation invalid(String participant, String correlationId, String origin, String value) {
        return Validation.builder()
                .code(CODE_INVALID)
                .severity(SEVERITY_ERROR)
                .attribute(ATTRIBUTE)
                .violation(
                        "The field eventTimestamp must match " + EventTimestampFormat.PATTERN
                                + " (example " + EventTimestampFormat.EXAMPLE + "). Received='" + value + "'"
                                + ". Participant=" + nullToEmpty(participant)
                                + ", correlationId=" + nullToEmpty(correlationId)
                                + ", origin=" + nullToEmpty(origin))
                .build();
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

    private static String nullToEmpty(String value) {
        return value != null ? value : "";
    }
}
