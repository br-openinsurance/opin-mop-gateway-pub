package br.com.opin.mopclient.gateway.application.service;

import br.com.opin.mopclient.anonymization.interfaces.dto.validation.Validation;
import br.com.opin.mopclient.gateway.interfaces.dto.RequestHeadersDTO;
import br.com.opin.mopclient.shared.util.EventTimestampFormat;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("EventTimestampValidationService (CA12–CA16)")
class EventTimestampValidationServiceTest {

    private final EventTimestampValidationService service = new EventTimestampValidationService();

    @Test
    @DisplayName("CA12 — missing eventTimestamp is inconsistent for CLIENT and SERVER")
    void shouldRecordMissingForClientAndServer() {
        Optional<Validation> client = service.validate(headers("client", null));
        Optional<Validation> server = service.validate(headers("server", ""));

        assertTrue(client.isPresent());
        assertEquals(EventTimestampValidationService.CODE_MISSING, client.get().getCode());
        assertTrue(server.isPresent());
        assertEquals(EventTimestampValidationService.CODE_MISSING, server.get().getCode());
        assertEquals(EventTimestampValidationService.ATTRIBUTE, client.get().getAttribute());
    }

    @Test
    @DisplayName("CA13 — ISO 8601 / RFC 3339 is accepted")
    void shouldAcceptCanonicalFormat() {
        Optional<Validation> result = service.validate(headers("client", EventTimestampFormat.EXAMPLE));

        assertTrue(result.isEmpty());
    }

    @Test
    @DisplayName("CA14 — missing offset, legacy h-separator and garbage are invalid or missing")
    void shouldRejectInvalidValues() {
        assertEquals(
                EventTimestampValidationService.CODE_INVALID,
                service.validate(headers("server", "2026-11-03T15:42:33")).orElseThrow().getCode());
        assertEquals(
                EventTimestampValidationService.CODE_INVALID,
                service.validate(headers("client", "2026-11-03T15h42:33Z")).orElseThrow().getCode());
        assertEquals(
                EventTimestampValidationService.CODE_INVALID,
                service.validate(headers("client", "03/11/2026")).orElseThrow().getCode());
        assertEquals(
                EventTimestampValidationService.CODE_MISSING,
                service.validate(headers("client", "   ")).orElseThrow().getCode());
    }

    @Test
    @DisplayName("CA16 — distinct valid timestamps for the same correlationId are both accepted")
    void shouldAcceptDifferentTimestampsForSameInteraction() {
        String correlationId = "fapi-same-interaction";
        Optional<Validation> first = service.validate(headersWithCorrelation("client", "2026-11-03T15:42:33Z", correlationId));
        Optional<Validation> second = service.validate(headersWithCorrelation("server", "2026-11-03T15:43:01Z", correlationId));

        assertTrue(first.isEmpty());
        assertTrue(second.isEmpty());
    }

    private static RequestHeadersDTO headers(String origin, String eventTimestamp) {
        return headersWithCorrelation(origin, eventTimestamp, "corr-ts");
    }

    private static RequestHeadersDTO headersWithCorrelation(String origin, String eventTimestamp, String correlationId) {
        return RequestHeadersDTO.builder()
                .origin(origin)
                .correlationId(correlationId)
                .clientSSId("participant-ss")
                .eventTimestamp(eventTimestamp)
                .build();
    }
}
