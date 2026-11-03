package br.com.opin.mopclient.validator.application.service;

import br.com.opin.mopclient.validator.shared.util.OpenApiPathMatcher;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Maps {@code swagger/v2/} spec files and MOP paths to Open Insurance phases,
 * aligned with the official wiki.
 */
final class OpenApiSpecPhaseCatalog {

    static final String CONSENT_FUNNEL_INGESTION_SPEC = "consent-funnel-ingestion.yaml";

    private static final Map<String, OpenInsurancePhase> BY_FILE = buildFileIndex();

    private OpenApiSpecPhaseCatalog() {
    }

    static OpenInsurancePhase phaseForFile(String fileName) {
        if (fileName == null) {
            return OpenInsurancePhase.INTERNAL;
        }
        OpenInsurancePhase mapped = BY_FILE.get(fileName);
        if (mapped != null) {
            return mapped;
        }
        Optional<String> canonical = OpenApiSpecFileVersion.canonicalFileName(fileName);
        if (canonical.isPresent()) {
            OpenInsurancePhase fromCanonical = BY_FILE.get(canonical.get());
            if (fromCanonical != null) {
                return fromCanonical;
            }
        }
        return phaseForFileNameHeuristic(fileName);
    }

    static boolean excludedFromOpenInsuranceValidation(String fileName) {
        if (CONSENT_FUNNEL_INGESTION_SPEC.equals(fileName)) {
            // Indexada para validação do ingresso PCM (`POST /data-funil-consents`), fora do header path MOP.
            return false;
        }
        return phaseForFile(fileName) == OpenInsurancePhase.INTERNAL;
    }

    static OpenInsurancePhase phaseForMopPath(String mopPath) {
        String normalized = OpenApiPathMatcher.normalizePath(mopPath);
        if (!normalized.startsWith(OpenApiPathMatcher.OPEN_INSURANCE_PREFIX)) {
            return OpenInsurancePhase.INTERNAL;
        }
        if (normalized.startsWith("/open-insurance/consents/")) {
            return OpenInsurancePhase.FASE_2_AND_3;
        }
        if (normalized.startsWith("/open-insurance/resources/")) {
            return OpenInsurancePhase.FASE_2_AND_3;
        }
        if (normalized.startsWith("/open-insurance/products-services/")
                || normalized.startsWith("/open-insurance/channels/")
                || normalized.startsWith("/open-insurance/discovery/")
                || normalized.startsWith("/open-insurance/admin/")) {
            return OpenInsurancePhase.FASE_1;
        }
        if (normalized.startsWith("/open-insurance/customers/")) {
            return OpenInsurancePhase.FASE_2;
        }
        if (isPhase3PathPrefix(normalized)) {
            return OpenInsurancePhase.FASE_3;
        }
        if (isPhase2InsurancePath(normalized)) {
            return OpenInsurancePhase.FASE_2;
        }
        return OpenInsurancePhase.INTERNAL;
    }

    static Optional<String> wikiUrlFor(OpenInsurancePhase phase) {
        return switch (phase) {
            case FASE_1 -> Optional.of(
                    "https://opinbrasil.atlassian.net/wiki/spaces/RDD/pages/753678/Fase+1+-+Dados+Abertos");
            case FASE_2 -> Optional.of(
                    "https://opinbrasil.atlassian.net/wiki/spaces/RDD/pages/786475/Fase+2+-+Dados+Relacionados+Movimenta+es");
            case FASE_3 -> Optional.of(
                    "https://opinbrasil.atlassian.net/wiki/spaces/RDD/pages/4391146/Fase+3+-+Servi+os+de+Inicia+o+de+Movimenta+o");
            case FASE_2_AND_3 -> Optional.of(
                    "https://opinbrasil.atlassian.net/wiki/spaces/RDD/pages/786475/Fase+2+-+Dados+Relacionados+Movimenta+es");
            case INTERNAL -> Optional.empty();
        };
    }

    private static boolean isPhase3PathPrefix(String normalized) {
        return normalized.startsWith("/open-insurance/claim-notification/")
                || normalized.startsWith("/open-insurance/endorsement/")
                || normalized.startsWith("/open-insurance/quote-")
                || normalized.startsWith("/open-insurance/contract-life-pension/")
                || normalized.startsWith("/open-insurance/withdrawal/")
                || normalized.startsWith("/open-insurance/dynamic-fields/")
                || normalized.startsWith("/open-insurance/webhook/");
    }

    private static boolean isPhase2InsurancePath(String normalized) {
        return normalized.startsWith("/open-insurance/insurance-");
    }

    private static OpenInsurancePhase phaseForFileNameHeuristic(String fileName) {
        if (fileName.startsWith("quote-") || fileName.startsWith("claim-notification")
                || fileName.startsWith("endorsement") || fileName.startsWith("dynamic-fields")
                || fileName.startsWith("webhook")) {
            return OpenInsurancePhase.FASE_3;
        }
        if (fileName.startsWith("insurance-") || fileName.startsWith("customers")) {
            return OpenInsurancePhase.FASE_2;
        }
        if (fileName.startsWith("consents_") || fileName.startsWith("resources_")) {
            return OpenInsurancePhase.FASE_2_AND_3;
        }
        return OpenInsurancePhase.FASE_1;
    }

    private static Map<String, OpenInsurancePhase> buildFileIndex() {
        Map<String, OpenInsurancePhase> index = new HashMap<>();

        // Fase 1 — https://opinbrasil.atlassian.net/wiki/spaces/RDD/pages/753678
        registerFase1(index,
                "data_channels.yaml",
                "intermediary.yaml",
                "intermediary_v2.yaml",
                "intermediary_v3.yaml",
                "referenced-network.yaml",
                "assistance-general-assets.yaml",
                "auto-extended-warranty.yaml",
                "auto-insurance.yaml",
                "business.yaml",
                "capitalization-title.yaml",
                "capitalization-title_v2.yaml",
                "capitalization-title_v3.yaml",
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
                "global-banking.yaml",
                "home-insurance.yaml",
                "housing.yaml",
                "life-pension.yaml",
                "lost-profit.yaml",
                "named-operational-risks.yaml",
                "pension-plan.yaml",
                "pension-plan_v2.yaml",
                "pension-plan_v3.yaml",
                "person.yaml",
                "person_v1.yaml",
                "person_v2.yaml",
                "person_v3.yaml",
                "private-guarantee.yaml",
                "public-guarantee.yaml",
                "rent-guarantee.yaml",
                "rural.yaml",
                "stop-loss.yaml",
                "transport.yaml");

        // Fase 2 — https://opinbrasil.atlassian.net/wiki/spaces/RDD/pages/786475
        registerFase2(index,
                "customers_v1.yaml",
                "customers_v2.yaml",
                "customers_v3.yaml",
                "insurance-acceptance-and-branches-abroad_v1.yaml",
                "insurance-acceptance-and-branches-abroad_v2.yaml",
                "insurance-acceptance-and-branches-abroad_v3.yaml",
                "insurance-auto_v1.yaml",
                "insurance-auto_v2.yaml",
                "insurance-auto_v3.yaml",
                "insurance-capitalization-title_v1.yaml",
                "insurance-capitalization-title_v2.yaml",
                "insurance-capitalization-title_v3.yaml",
                "insurance-financial-assistance_v1.yaml",
                "insurance-financial-assistance_v2.yaml",
                "insurance-financial-assistance_v3.yaml",
                "insurance-financial-risk_v1.yaml",
                "insurance-financial-risk_v2.yaml",
                "insurance-financial-risk_v3.yaml",
                "insurance-housing_v1.yaml",
                "insurance-housing_v2.yaml",
                "insurance-housing_v3.yaml",
                "insurance-life-pension_v1.yaml",
                "insurance-life-pension_v2.yaml",
                "insurance-life-pension_v3.yaml",
                "insurance-patrimonial_v1.yaml",
                "insurance-patrimonial_v2.yaml",
                "insurance-patrimonial_v3.yaml",
                "insurance-pension-plan_v1.yaml",
                "insurance-pension-plan_v2.yaml",
                "insurance-pension-plan_v3.yaml",
                "insurance-person_v1.yaml",
                "insurance-person_v2.yaml",
                "insurance-person_v3.yaml",
                "insurance-responsibility_v1.yaml",
                "insurance-responsibility_v2.yaml",
                "insurance-responsibility_v3.yaml",
                "insurance-rural_v1.yaml",
                "insurance-rural_v2.yaml",
                "insurance-rural_v3.yaml",
                "insurance-transport_v1.yaml",
                "insurance-transport_v2.yaml",
                "insurance-transport_v3.yaml");

        // Consents/Resources: wiki Current = v3, Retired = v2; v1 permanece historico
        register(index, OpenInsurancePhase.FASE_2_AND_3,
                "consents_v1.yaml",
                "consents_v2.yaml",
                "consents_v3.yaml",
                "resources_v1.yaml",
                "resources_v2.yaml",
                "resources_v3.yaml");

        // Fase 3 — https://opinbrasil.atlassian.net/wiki/spaces/RDD/pages/4391146
        registerFase3(index,
                "claim-notification_v1.yaml",
                "claim-notification_v2.yaml",
                "claim-notification_v3.yaml",
                "dynamic-fields_v1.yaml",
                "dynamic-fields_v2.yaml",
                "dynamic-fields_v3.yaml",
                "endorsement_v1.yaml",
                "endorsement_v2.yaml",
                "quote-acceptance-and-branches-abroad_v1.yaml",
                "quote-acceptance-and-branches-abroad_v2.yaml",
                "quote-acceptance-and-branches-abroad_v3.yaml",
                "quote-auto_v1.yaml",
                "quote-auto_v2.yaml",
                "quote-auto_v3.yaml",
                "quote-capitalization-title_v1.yaml",
                "quote-capitalization-title_v2.yaml",
                "quote-capitalization-title_v3.yaml",
                "quote-financial-risk_v1.yaml",
                "quote-financial-risk_v2.yaml",
                "quote-financial-risk_v3.yaml",
                "quote-housing_v1.yaml",
                "quote-housing_v2.yaml",
                "quote-housing_v3.yaml",
                "quote-life-pension_v1.yaml",
                "quote-life-pension_v2.yaml",
                "quote-life-pension_v3.yaml",
                "quote-life-pension-withdrawal_v1.yaml",
                "quote-life-pension-withdrawal_v2.yaml",
                "quote-life-pension-withdrawal_v3.yaml",
                "quote-patrimonial_v1.yaml",
                "quote-patrimonial_v2.yaml",
                "quote-patrimonial_v3.yaml",
                "quote-person_v1.yaml",
                "quote-person_v2.yaml",
                "quote-person_v3.yaml",
                "quote-responsibility_v1.yaml",
                "quote-responsibility_v2.yaml",
                "quote-responsibility_v3.yaml",
                "quote-rural_v1.yaml",
                "quote-rural_v2.yaml",
                "quote-rural_v3.yaml",
                "quote-transport_v1.yaml",
                "quote-transport_v2.yaml",
                "quote-transport_v3.yaml",
                "webhook.yaml",
                "webhook_v2.yaml");

        // Infraestrutura PCM (ingresso próprio, fora do header path MOP)
        register(index, OpenInsurancePhase.INTERNAL,
                "consent-funnel-ingestion.yaml");

        // Discovery e métricas administrativas (Diretório) — validadas no header path
        registerFase1(index,
                "discovery.yaml",
                "admin_metrics.yaml");

        return Map.copyOf(index);
    }

    private static void registerFase1(Map<String, OpenInsurancePhase> index, String... files) {
        register(index, OpenInsurancePhase.FASE_1, files);
    }

    private static void registerFase2(Map<String, OpenInsurancePhase> index, String... files) {
        register(index, OpenInsurancePhase.FASE_2, files);
    }

    private static void registerFase3(Map<String, OpenInsurancePhase> index, String... files) {
        register(index, OpenInsurancePhase.FASE_3, files);
    }

    private static void register(Map<String, OpenInsurancePhase> index, OpenInsurancePhase phase, String... files) {
        for (String file : files) {
            index.put(file, phase);
        }
    }
}
