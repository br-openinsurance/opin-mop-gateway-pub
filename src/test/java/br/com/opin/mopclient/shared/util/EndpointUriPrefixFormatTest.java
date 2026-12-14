package br.com.opin.mopclient.shared.util;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EndpointUriPrefixFormatTest {

    @Test
    @DisplayName("Absence is valid")
    void absent() {
        assertTrue(EndpointUriPrefixFormat.isValid(null));
        assertTrue(EndpointUriPrefixFormat.isValid("  "));
    }

    @Test
    @DisplayName("Accepts host with optional http(s) scheme")
    void validHosts() {
        assertTrue(EndpointUriPrefixFormat.isValid("https://api.organizacao.com.br"));
        assertTrue(EndpointUriPrefixFormat.isValid("http://api.organizacao.com.br"));
        assertTrue(EndpointUriPrefixFormat.isValid("api.organizacao.com.br"));
    }

    @Test
    @DisplayName("Rejects short values, paths and non-domain strings")
    void invalid() {
        assertFalse(EndpointUriPrefixFormat.isValid("ab.co"));
        assertFalse(EndpointUriPrefixFormat.isValid("https://api.organizacao.com.br/v1"));
        assertFalse(EndpointUriPrefixFormat.isValid("nao-e-uri"));
    }
}