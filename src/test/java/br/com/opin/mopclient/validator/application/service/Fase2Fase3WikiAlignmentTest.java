package br.com.opin.mopclient.validator.application.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("Fase 2 e 3 — wiki Current/Retired/Developing")
class Fase2Fase3WikiAlignmentTest {

    @Test
    @DisplayName("Fase 2 insurance Current v2, Retired v1, Developing v3")
    void fase2InsuranceVersionsStaySeparated() {
        assertTrue(new ClassPathResource("swagger/v1/insurance-auto_v1.yaml").exists());
        assertTrue(new ClassPathResource("swagger/v2/insurance-auto_v2.yaml").exists());
        assertTrue(new ClassPathResource("swagger/v3/insurance-auto_v3.yaml").exists());
        assertTrue(new ClassPathResource("swagger/v1/customers_v1.yaml").exists());
        assertTrue(new ClassPathResource("swagger/v2/customers_v2.yaml").exists());
        assertTrue(new ClassPathResource("swagger/v3/customers_v3.yaml").exists());

        var registry = new OpenApiCurrentSpecRegistry();
        assertEquals("insurance-auto_v1.yaml", registry.resolve(
                "/open-insurance/insurance-auto/v1/insurance-auto/abc-123/policy-info")
                .orElseThrow().sourceFile());
        assertEquals("insurance-auto_v2.yaml", registry.resolve(
                "/open-insurance/insurance-auto/v2/insurance-auto/abc-123/policy-info")
                .orElseThrow().sourceFile());
        assertEquals("insurance-auto_v3.yaml", registry.resolve(
                "/open-insurance/insurance-auto/v3/insurance-auto/abc-123/policy-info")
                .orElseThrow().sourceFile());
        assertEquals("customers_v2.yaml", registry.resolve(
                "/open-insurance/customers/v2/personal/identifications")
                .orElseThrow().sourceFile());
        assertEquals("customers_v3.yaml", registry.resolve(
                "/open-insurance/customers/v3/personal/identifications")
                .orElseThrow().sourceFile());
    }

    @Test
    @DisplayName("Consents Current is v3 and Retired is v2")
    void consentsCurrentIsV3() {
        var registry = new OpenApiCurrentSpecRegistry();
        assertEquals("consents_v3.yaml", registry.resolve(
                "/open-insurance/consents/v3/consents").orElseThrow().sourceFile());
        assertEquals("consents_v2.yaml", registry.resolve(
                "/open-insurance/consents/v2/consents").orElseThrow().sourceFile());
        assertEquals("consents_v1.yaml", registry.resolve(
                "/open-insurance/consents/v1/consents").orElseThrow().sourceFile());
    }

    @Test
    @DisplayName("Fase 3 quote and webhook versions stay separated")
    void fase3QuoteAndWebhookVersionsStaySeparated() {
        assertTrue(new ClassPathResource("swagger/v1/quote-auto_v1.yaml").exists());
        assertTrue(new ClassPathResource("swagger/v1/dynamic-fields_v1.yaml").exists());
        assertTrue(new ClassPathResource("swagger/v2/webhook_v2.yaml").exists());
        assertTrue(new ClassPathResource("swagger/v3/quote-auto_v3.yaml").exists());

        var registry = new OpenApiCurrentSpecRegistry();
        assertEquals("quote-auto_v2.yaml", registry.resolve(
                "/open-insurance/quote-auto/v2/lead/request").orElseThrow().sourceFile());
        assertEquals("quote-auto_v1.yaml", registry.resolve(
                "/open-insurance/quote-auto/v1/lead/request").orElseThrow().sourceFile());
        assertEquals("webhook.yaml", registry.resolve(
                "/open-insurance/webhook/v1/quote/v1/request/consent-1/quote-status")
                .orElseThrow().sourceFile());
        assertEquals("webhook_v2.yaml", registry.resolve(
                "/open-insurance/webhook/v2/quote/v1/request/consent-1/quote-status")
                .orElseThrow().sourceFile());
    }
}
