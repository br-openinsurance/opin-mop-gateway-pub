package br.com.opin.mopclient.gateway.application.service;

import br.com.opin.mopclient.anonymization.interfaces.dto.validation.Validation;
import br.com.opin.mopclient.gateway.interfaces.dto.RequestHeadersDTO;
import br.com.opin.mopclient.validator.application.service.OpenApiCurrentSpecRegistry;
import br.com.opin.mopclient.validator.application.service.OpenInsurancePhase;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("ConsentIdValidationService (RN01–RN04)")
class ConsentIdValidationServiceTest {

    private static final String PHASE2_PATH = "/open-insurance/customers/v1/personal/identifications";
    private static final String WEBHOOK_EXCEPTION =
            "/open-insurance/webhook/v1/products-services/something/capitalization-title";

    @Mock
    private OpenApiCurrentSpecRegistry specRegistry;

    @InjectMocks
    private ConsentIdValidationService service;

    @Test
    @DisplayName("CA06 — missing consentId on phase 2 Response 2xx yields MISSING_CONSENT_ID")
    void shouldRecordInconsistencyWhenConsentIdMissingOnApplicableEvent() {
        when(specRegistry.phaseForPath(anyString())).thenReturn(OpenInsurancePhase.FASE_2);

        Optional<Validation> result = service.validate(responseHeaders(PHASE2_PATH, "200", null));

        assertTrue(result.isPresent());
        assertEquals(ConsentIdValidationService.CODE_MISSING_CONSENT_ID, result.get().getCode());
        assertEquals(ConsentIdValidationService.SEVERITY_ERROR, result.get().getSeverity());
        assertEquals(ConsentIdValidationService.ATTRIBUTE_CONSENT_ID, result.get().getAttribute());
    }

    @Test
    @DisplayName("CA01 — present consentId does not yield inconsistency")
    void shouldNotRecordWhenConsentIdPresent() {
        when(specRegistry.phaseForPath(anyString())).thenReturn(OpenInsurancePhase.FASE_3);

        Optional<Validation> result = service.validate(
                responseHeaders(PHASE2_PATH, "201", "urn:opin:consent-ok"));

        assertTrue(result.isEmpty());
    }

    @Test
    @DisplayName("CA03 — Client/Server Request never validates consentId")
    void shouldSkipRequestEvents() {
        Optional<Validation> result = service.validate(RequestHeadersDTO.builder()
                .origin("client")
                .httpType("Request")
                .statusCode("200")
                .path(PHASE2_PATH)
                .clientSSId("part-1")
                .build());

        assertTrue(result.isEmpty());
        verify(specRegistry, never()).phaseForPath(anyString());
    }

    @Test
    @DisplayName("CA04 — Response outside 2xx does not require consentId")
    void shouldSkipNonSuccessStatus() {
        Optional<Validation> result = service.validate(responseHeaders(PHASE2_PATH, "400", null));

        assertTrue(result.isEmpty());
        verify(specRegistry, never()).phaseForPath(anyString());
    }

    @Test
    @DisplayName("CA04 — Response without statusCode does not require consentId")
    void shouldSkipMissingStatusCode() {
        Optional<Validation> result = service.validate(responseHeaders(PHASE2_PATH, null, null));

        assertTrue(result.isEmpty());
        verify(specRegistry, never()).phaseForPath(anyString());
    }

    @Test
    @DisplayName("Dynamic Fields API Response 2xx does not require consentId")
    void shouldSkipDynamicFieldsApi() {
        Optional<Validation> result = service.validate(responseHeaders(
                "/open-insurance/dynamic-fields/v2/damage-and-person", "200", null));

        assertTrue(result.isEmpty());
        verify(specRegistry, never()).phaseForPath(anyString());
    }

    @Test
    @DisplayName("CA05 — webhook exception paths do not require consentId")
    void shouldSkipWebhookExceptions() {
        Optional<Validation> result = service.validate(responseHeaders(WEBHOOK_EXCEPTION, "200", null));

        assertTrue(result.isEmpty());
        verify(specRegistry, never()).phaseForPath(anyString());
    }

    @Test
    @DisplayName("CA02 — phase 1 Response 2xx does not require consentId")
    void shouldSkipPhase1() {
        when(specRegistry.phaseForPath(anyString())).thenReturn(OpenInsurancePhase.FASE_1);

        Optional<Validation> result = service.validate(
                responseHeaders("/open-insurance/channels/v1/branches", "200", null));

        assertTrue(result.isEmpty());
    }

    @Test
    @DisplayName("RN03 — exception requires both prefix and suffix")
    void webhookExceptionRequiresPrefixAndSuffix() {
        assertTrue(ConsentIdValidationService.isWebhookException(WEBHOOK_EXCEPTION));
        assertTrue(ConsentIdValidationService.isWebhookException(
                "/open-insurance/webhook/v2/dynamic-fields/foo/damage-and-person"));
        assertFalse(ConsentIdValidationService.isWebhookException(
                "/open-insurance/webhook/v1/products-services/other"));
        assertFalse(ConsentIdValidationService.isWebhookException(
                "/open-insurance/customers/v1/capitalization-title"));
    }

    @Test
    @DisplayName("CA02 — Client Response 2xx of phase 2/3 requires consentId")
    void shouldApplyToClientResponse() {
        when(specRegistry.phaseForPath(anyString())).thenReturn(OpenInsurancePhase.FASE_2_AND_3);

        Optional<Validation> result = service.validate(RequestHeadersDTO.builder()
                .origin("client")
                .httpType("Response")
                .statusCode("204")
                .path("/open-insurance/consents/v3/consents/urn:x")
                .clientSSId("ss-1")
                .build());

        assertTrue(result.isPresent());
        assertEquals(ConsentIdValidationService.CODE_MISSING_CONSENT_ID, result.get().getCode());
    }

    @Test
    @DisplayName("CA06 — blank consentId is treated as missing")
    void shouldTreatBlankConsentIdAsMissing() {
        when(specRegistry.phaseForPath(anyString())).thenReturn(OpenInsurancePhase.FASE_2);

        Optional<Validation> result = service.validate(responseHeaders(PHASE2_PATH, "200", "   "));

        assertTrue(result.isPresent());
    }

    @Test
    @DisplayName("RN02 — only 200–299 count as success")
    void successStatusCodeRange() {
        assertTrue(ConsentIdValidationService.isSuccessStatusCode("200"));
        assertTrue(ConsentIdValidationService.isSuccessStatusCode("299"));
        assertFalse(ConsentIdValidationService.isSuccessStatusCode("199"));
        assertFalse(ConsentIdValidationService.isSuccessStatusCode("300"));
        assertFalse(ConsentIdValidationService.isSuccessStatusCode(""));
        assertFalse(ConsentIdValidationService.isSuccessStatusCode(null));
    }

    private static RequestHeadersDTO responseHeaders(String path, String statusCode, String consentId) {
        return RequestHeadersDTO.builder()
                .origin("server")
                .httpType("Response")
                .statusCode(statusCode)
                .path(path)
                .correlationId("corr-test")
                .clientSSId("participant-ss")
                .consentId(consentId)
                .build();
    }
}
