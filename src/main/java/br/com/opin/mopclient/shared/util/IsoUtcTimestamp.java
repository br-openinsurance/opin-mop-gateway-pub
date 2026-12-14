package br.com.opin.mopclient.shared.util;

import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;

/**
 * Timestamp gerado pelo MOP Client no recebimento do evento (RN01–RN03).
 * <p>
 * Não usa o {@code eventTimestamp} informado pela participante.
 * Formato ISO 8601 em UTC, com precisão de milissegundos: {@code yyyy-MM-dd'T'HH:mm:ss.SSS'Z'}.
 * Exemplo: {@code 2026-09-24T21:26:35.123Z}.
 */
public final class IsoUtcTimestamp {

    public static final String PATTERN = "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'";
    public static final String REGEX = "^\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}\\.\\d{3}Z$";

    private static final DateTimeFormatter FORMATTER =
            DateTimeFormatter.ofPattern(PATTERN).withZone(ZoneOffset.UTC);

    private IsoUtcTimestamp() {
    }

    public static String now() {
        return format(Instant.now());
    }

    public static String format(Instant instant) {
        return FORMATTER.format(instant.truncatedTo(ChronoUnit.MILLIS));
    }

    /**
     * Converte ISO-8601 para UTC com milissegundos ({@code yyyy-MM-dd'T'HH:mm:ss.SSS'Z'}).
     * Valor vazio ou inválido gera o instante atual.
     */
    public static String normalizeOrNow(String value) {
        if (value == null || value.isBlank()) {
            return now();
        }
        if (value.matches(REGEX)) {
            return value;
        }
        try {
            return format(Instant.parse(value));
        } catch (DateTimeParseException ex) {
            return now();
        }
    }
}
