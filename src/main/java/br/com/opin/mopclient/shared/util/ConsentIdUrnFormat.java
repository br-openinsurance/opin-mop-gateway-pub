package br.com.opin.mopclient.shared.util;

import java.util.regex.Pattern;

/**
 * {@code consentId} as URN (RFC 8141), matching the Open Insurance consent identifier:
 * {@code urn:<namespace-id>:<nss>} with max length 256.
 */
public final class ConsentIdUrnFormat {

    public static final String EXAMPLE = "urn:prudential:C1DD93123";
    public static final int MAX_LENGTH = 256;
    public static final String REGEX =
            "^urn:[a-zA-Z0-9][a-zA-Z0-9-]{0,31}:[a-zA-Z0-9()+,\\-.:=@;$_!*'%/?#]+$";

    private static final Pattern PATTERN = Pattern.compile(REGEX);

    private ConsentIdUrnFormat() {
    }

    public static boolean isValid(String value) {
        if (value == null || value.isBlank()) {
            return false;
        }
        String trimmed = value.trim();
        if (trimmed.length() > MAX_LENGTH) {
            return false;
        }
        return PATTERN.matcher(trimmed).matches();
    }
}
