package br.com.opin.mopclient.validator.application.service;

import br.com.opin.mopclient.validator.shared.util.FileUtils;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.openapi4j.parser.OpenApi3Parser;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;

import java.io.InputStream;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("swagger/v3+v2 integrity")
class SwaggerCurrentSpecsIntegrityTest {

    private static final String V3_SPECS_PATTERN = "classpath*:swagger/v3/*.yaml";
    private static final String V2_SPECS_PATTERN = "classpath*:swagger/v2/*.yaml";

    static Stream<String> swaggerCurrentYamlFiles() throws Exception {
        PathMatchingResourcePatternResolver resolver = new PathMatchingResourcePatternResolver();
        Resource[] v3 = resolver.getResources(V3_SPECS_PATTERN);
        Resource[] v2 = resolver.getResources(V2_SPECS_PATTERN);
        assertTrue(v3.length + v2.length > 0, "expected swagger/v3 or swagger/v2 yaml resources on the test classpath");
        return Stream.concat(Stream.of(v3), Stream.of(v2))
                .map(Resource::getFilename)
                .filter(fileName -> fileName != null)
                .filter(fileName -> !OpenApiSpecPhaseCatalog.excludedFromOpenInsuranceValidation(fileName))
                .sorted();
    }

    @Test
    @DisplayName("registry loads every swagger/v3+v2 yaml without failures")
    void registryLoadsAllSpecs() {
        OpenApiCurrentSpecRegistry registry = new OpenApiCurrentSpecRegistry();
        assertDoesNotThrow(registry::loadAllSpecs);
        assertTrue(registry.loadedSpecFileCount() > 0);
        assertTrue(registry.routeCount() > 0);
        assertTrue(registry.failedSpecFiles().isEmpty(), () -> "failed specs: " + registry.failedSpecFiles());
    }

    @ParameterizedTest(name = "parses {0}")
    @MethodSource("swaggerCurrentYamlFiles")
    @DisplayName("each swagger/v3|v2 yaml parses with openapi4j")
    void eachYamlParses(String fileName) throws Exception {
        PathMatchingResourcePatternResolver resolver = new PathMatchingResourcePatternResolver();
        Resource resource = resolver.getResource("classpath:swagger/v3/" + fileName);
        if (!resource.exists()) {
            resource = resolver.getResource("classpath:swagger/v2/" + fileName);
        }
        assertTrue(resource.exists(), fileName + " must exist on classpath under swagger/v3 or swagger/v2");

        try (InputStream inputStream = resource.getInputStream()) {
            var openApi = new OpenApi3Parser().parse(FileUtils.inputStreamToFile(inputStream, fileName), true);
            assertNotNull(openApi.getPaths(), fileName + " must define paths");
            assertFalse(openApi.getPaths().isEmpty(), fileName + " must not have an empty paths section");
        }
    }
}
