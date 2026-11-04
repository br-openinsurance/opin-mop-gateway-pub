package br.com.opin.mopclient.shared.util;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;

/**
 * Instant of the interaction event as reported by the participant:
 * {@code YYYY-MM-DDTHHhmm:ss} (example {@code 2026-11-03T15h42:33}).
 */
public final class EventTimestampFormat {

    public static final String PATTERN = "YYYY-MM-DDTHHhmm:ss";
    public static final String EXAMPLE = "2026-11-03T15h42:33";
    public static final String JAVA_PATTERN = "uuuu-MM-dd'T'HH'h'mm:ss";

    private static final DateTimeFormatter FORMATTER =
            DateTimeFormatter.ofPattern(JAVA_PATTERN).withResolverStyle(ResolverStyle.STRICT);

    private EventTimestampFormat() {
    }

    public static boolean isValid(String value) {
        if (value == null || value.isBlank()) {
            return false;
        }
        try {
            LocalDateTime.parse(value.trim(), FORMATTER);
            return true;
        } catch (DateTimeParseException ex) {
            return false;
        }
    }
}
