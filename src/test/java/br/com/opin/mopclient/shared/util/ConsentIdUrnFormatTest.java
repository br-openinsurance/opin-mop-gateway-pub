package br.com.opin.mopclient.shared.util;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("ConsentIdUrnFormat")
class ConsentIdUrnFormatTest {

    @Test
    @DisplayName("Accepts RFC8141 URN consent identifiers")
    void shouldAcceptValidUrns() {
        assertTrue(ConsentIdUrnFormat.isValid("urn:prudential:C1DD93123"));
        assertTrue(ConsentIdUrnFormat.isValid("urn:opin:consent-abc"));
        assertTrue(ConsentIdUrnFormat.isValid("urn:bancoex:C1DD33123"));
    }

    @Test
    @DisplayName("Rejects blank, non-URN and oversize values")
    void shouldRejectInvalidValues() {
        assertFalse(ConsentIdUrnFormat.isValid(null));
        assertFalse(ConsentIdUrnFormat.isValid(""));
        assertFalse(ConsentIdUrnFormat.isValid("C1DD93123"));
        assertFalse(ConsentIdUrnFormat.isValid("URN:prudential:C1DD93123"));
        assertFalse(ConsentIdUrnFormat.isValid("urn:C1DD93123"));
        assertFalse(ConsentIdUrnFormat.isValid("urn:" + "a".repeat(32) + ":x"));
        assertFalse(ConsentIdUrnFormat.isValid("urn:ok:" + "x".repeat(260)));
    }
}
