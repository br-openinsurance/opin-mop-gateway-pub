package br.com.opin.mopclient.shared.util;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("IsoUtcTimestamp")
class IsoUtcTimestampTest {

    @Test
    @DisplayName("formats UTC with millisecond precision")
    void formatsWithMillis() {
        Instant instant = Instant.parse("2026-10-15T17:44:33.014304846Z");
        assertEquals("2026-10-15T17:44:33.014Z", IsoUtcTimestamp.format(instant));
    }

    @Test
    @DisplayName("now matches yyyy-MM-dd'T'HH:mm:ss.SSS'Z'")
    void nowMatchesContract() {
        assertTrue(IsoUtcTimestamp.now().matches(IsoUtcTimestamp.REGEX));
    }

    @Test
    @DisplayName("keeps three millisecond digits and drops nanos")
    void normalizesNanos() {
        assertEquals(
                "2026-10-15T17:44:33.014Z",
                IsoUtcTimestamp.normalizeOrNow("2026-10-15T17:44:33.014304846Z"));
    }

    @Test
    @DisplayName("adds .000 when the source has no fraction")
    void addsMillisWhenAbsent() {
        assertEquals(
                "2026-09-24T21:26:35.000Z",
                IsoUtcTimestamp.normalizeOrNow("2026-09-24T21:26:35Z"));
    }
}
