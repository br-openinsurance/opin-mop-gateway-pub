package br.com.opin.mopclient.validator.application.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("Fase 1 Dados Abertos — wiki Current/Retired/Certifying")
class Fase1OpenDataWikiAlignmentTest {

    private static final List<String> CURRENT_V2 = List.of(
            "data_channels_v2.yaml",
            "intermediary_v2.yaml",
            "referenced-network_v2.yaml",
            "assistance-general-assets_v2.yaml",
            "auto-extended-warranty_v2.yaml",
            "auto-insurance_v2.yaml",
            "business_v2.yaml",
            "capitalization-title_v2.yaml",
            "condominium_v2.yaml",
            "cyber-risk_v2.yaml",
            "directors-officers-liability_v2.yaml",
            "domestic-credit_v2.yaml",
            "engineering_v2.yaml",
            "environmental-liability_v2.yaml",
            "equipment-breakdown_v2.yaml",
            "errors-omissions-liability_v2.yaml",
            "export-credit_v2.yaml",
            "extended-warranty_v2.yaml",
            "financial-risk_v2.yaml",
            "general-liability_v2.yaml",
            "home-insurance_v2.yaml",
            "housing_v2.yaml",
            "life-pension_v2.yaml",
            "lost-profit_v2.yaml",
            "pension-plan_v2.yaml",
            "person_v2.yaml",
            "private-guarantee_v2.yaml",
            "public-guarantee_v2.yaml",
            "rent-guarantee_v2.yaml",
            "rural_v2.yaml",
            "stop-loss_v2.yaml",
            "transport_v2.yaml");

    private static final List<String> RETIRED_V1 = List.of(
            "data_channels.yaml",
            "intermediary.yaml",
            "referenced-network.yaml",
            "assistance-general-assets.yaml",
            "auto-extended-warranty.yaml",
            "auto-insurance.yaml",
            "business.yaml",
            "capitalization-title.yaml",
            "condominium.yaml",
            "cyber-risk.yaml",
            "directors-officers-liability.yaml",
            "domestic-credit.yaml",
            "engineering.yaml",
            "environmental-liability.yaml",
            "equipment-breakdown.yaml",
            "errors-omissions-liability.yaml",
            "export-credit.yaml",
            "extended-warranty.yaml",
            "financial-risk.yaml",
            "general-liability.yaml",
            "home-insurance.yaml",
            "housing.yaml",
            "life-pension.yaml",
            "lost-profit.yaml",
            "named-operational-risks.yaml",
            "pension-plan.yaml",
            "person_v1.yaml",
            "private-guarantee.yaml",
            "public-guarantee.yaml",
            "rent-guarantee.yaml",
            "rural.yaml",
            "stop-loss.yaml",
            "transport.yaml");

    @Test
    @DisplayName("Current 2.0.0 exists under swagger/v2")
    void currentSpecsExistInV2() {
        CURRENT_V2.forEach(file -> assertTrue(
                new ClassPathResource("swagger/v2/" + file).exists(),
                "missing Current spec swagger/v2/" + file));
        assertEquals(32, CURRENT_V2.size());
    }

    @Test
    @DisplayName("Retired 1.x exists under swagger/v1")
    void retiredSpecsExistInV1() {
        RETIRED_V1.forEach(file -> assertTrue(
                new ClassPathResource("swagger/v1/" + file).exists(),
                "missing Retired spec swagger/v1/" + file));
    }

    @Test
    @DisplayName("Certifying 3.x exists under swagger/v3 for Current APIs")
    void certifyingSpecsExistInV3() {
        CURRENT_V2.forEach(file -> {
            String v3 = file.replace("_v2.yaml", "_v3.yaml");
            assertTrue(
                    new ClassPathResource("swagger/v3/" + v3).exists(),
                    "missing Certifying spec swagger/v3/" + v3);
        });
    }

    @Test
    @DisplayName("resolves Fase 1 Current path on products-services/v2")
    void resolvesFase1CurrentPath() {
        var registry = new OpenApiCurrentSpecRegistry();
        registry.loadAllSpecs();
        var resolution = registry.resolve("/open-insurance/products-services/v2/business");
        assertTrue(resolution.isPresent());
        assertEquals(OpenInsurancePhase.FASE_1, resolution.orElseThrow().phase());
        assertEquals("business_v2.yaml", resolution.orElseThrow().sourceFile());
    }

    @Test
    @DisplayName("v1 path keeps Retired spec even when Current v2 exists")
    void v1PathDoesNotUseV2Copy() {
        var registry = new OpenApiCurrentSpecRegistry();
        assertEquals("business.yaml", registry.resolve(
                "/open-insurance/products-services/v1/business").orElseThrow().sourceFile());
        assertEquals("business_v3.yaml", registry.resolve(
                "/open-insurance/products-services/v3/business").orElseThrow().sourceFile());
    }
}
