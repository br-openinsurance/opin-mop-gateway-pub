package br.com.opin.mopclient.shared.util;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("EventTimestampFormat")
class EventTimestampFormatTest {

    @Test
    @DisplayName("Accepts RFC 3339 with Z, offset and fractional seconds")
    void shouldAcceptRfc3339() {
        assertTrue(EventTimestampFormat.isValid("2026-11-03T15:42:33Z"));
        assertTrue(EventTimestampFormat.isValid("2026-11-03T15:42:33.123Z"));
        assertTrue(EventTimestampFormat.isValid("2026-12-08T18:42:33-03:00"));
        assertTrue(EventTimestampFormat.isValid("2026-01-01T00:00:00Z"));
    }

    @Test
    @DisplayName("Rejects the legacy h-separator, missing offset and impossible dates")
    void shouldRejectInvalidValues() {
        assertFalse(EventTimestampFormat.isValid(null));
        assertFalse(EventTimestampFormat.isValid(""));
        assertFalse(EventTimestampFormat.isValid("2026-11-03T15h42:33"));
        assertFalse(EventTimestampFormat.isValid("2026-11-03T15:42:33"));
        assertFalse(EventTimestampFormat.isValid("2026-13-03T15:42:33Z"));
        assertFalse(EventTimestampFormat.isValid("2026-11-03T24:00:00Z"));
    }
}
