package br.com.opin.mopclient.shared.util;

import java.net.URI;
import java.util.regex.Pattern;

/**
 * Optional header {@code endpointUriPrefix}: base-URL prefix of the reported endpoint.
 * Absence is valid. A present value must be a URI of at least {@link #MIN_LENGTH} characters
 * matching {@link #REGEX}.
 */
public final class EndpointUriPrefixFormat {

    public static final String HEADER = "endpointUriPrefix";
    public static final int MIN_LENGTH = 8;
    public static final String REGEX = "^(https?://)?([a-zA-Z0-9-]+\\.)+[a-zA-Z-]{2,}$";
    public static final String EXAMPLE = "https://api.organizacao.com.br";

    public static final String VIOLATION =
            "Header 'endpointUriPrefix' must be a URI of at least " + MIN_LENGTH
                    + " characters matching " + REGEX;

    private static final Pattern PATTERN = Pattern.compile(REGEX);

    private EndpointUriPrefixFormat() {
    }

    /**
     * @return {@code true} when the header is absent or satisfies type, URI format, pattern and minimum length
     */
    public static boolean isValid(String value) {
        if (value == null || value.isBlank()) {
            return true;
        }
        String trimmed = value.trim();
        if (trimmed.length() < MIN_LENGTH || !PATTERN.matcher(trimmed).matches()) {
            return false;
        }
        return isHttpUri(trimmed);
    }

    private static boolean isHttpUri(String value) {
        try {
            URI uri = new URI(value);
            if (uri.getScheme() == null) {
                return new URI("https://" + value).getHost() != null;
            }
            String scheme = uri.getScheme();
            return ("http".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme))
                    && uri.getHost() != null;
        } catch (Exception ex) {
            return false;
        }
    }
}
