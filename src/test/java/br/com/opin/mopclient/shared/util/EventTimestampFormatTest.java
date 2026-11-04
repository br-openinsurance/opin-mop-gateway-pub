package br.com.opin.mopclient.shared.util;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("EventTimestampFormat")
class EventTimestampFormatTest {

    @Test
    @DisplayName("Accepts the documented example and calendar-valid values")
    void shouldAcceptCanonicalValues() {
        assertTrue(EventTimestampFormat.isValid("2026-11-03T15h42:33"));
        assertTrue(EventTimestampFormat.isValid("2026-01-01T00h00:00"));
        assertTrue(EventTimestampFormat.isValid("2026-12-31T23h59:59"));
    }

    @Test
    @DisplayName("Rejects empty, ISO-8601 with colon and impossible calendar values")
    void shouldRejectInvalidValues() {
        assertFalse(EventTimestampFormat.isValid(null));
        assertFalse(EventTimestampFormat.isValid(""));
        assertFalse(EventTimestampFormat.isValid("2026-11-03T15:42:33"));
        assertFalse(EventTimestampFormat.isValid("2026-11-03T15h42:33.000"));
        assertFalse(EventTimestampFormat.isValid("2026-13-03T15h42:33"));
        assertFalse(EventTimestampFormat.isValid("2026-11-03T24h00:00"));
    }
}
