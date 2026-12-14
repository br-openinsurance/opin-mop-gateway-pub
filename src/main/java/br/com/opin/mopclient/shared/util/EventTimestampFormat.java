package br.com.opin.mopclient.shared.util;

import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;

/**
 * Instant of the interaction event as reported by the participant.
 * ISO 8601 / RFC 3339, with a timezone offset ({@code Z} or {@code ±HH:MM}).
 * Example: {@code 2026-11-03T15:42:33Z}.
 */
public final class EventTimestampFormat {

    public static final String PATTERN = "ISO 8601 / RFC 3339";
    public static final String EXAMPLE = "2026-11-03T15:42:33Z";

    private EventTimestampFormat() {
    }

    public static boolean isValid(String value) {
        if (value == null || value.isBlank()) {
            return false;
        }
        try {
            OffsetDateTime.parse(value.trim());
            return true;
        } catch (DateTimeParseException ex) {
            return false;
        }
    }
}
