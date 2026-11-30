package br.com.opin.mopclient.gateway.interfaces.controller;

import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * ReDoc UI for the MOP Client OpenAPI contracts (rastreio and funil).
 * <p>
 * With {@code server.servlet.context-path=/v1}: {@code GET /v1/docs}.
 * With the local profile ({@code /v1/anonymize}): {@code GET /v1/anonymize/docs}.
 */
@RestController
@RequestMapping("/docs")
public class OpenApiRedocController {

    private static final MediaType YAML = MediaType.parseMediaType("application/yaml");
    private static final MediaType HTML = MediaType.TEXT_HTML;

    @GetMapping(produces = MediaType.TEXT_HTML_VALUE)
    public ResponseEntity<Resource> redocPage() {
        return resource("static/docs/redoc.html", HTML, "redoc.html");
    }

    @GetMapping("/specs/gateway.yml")
    public ResponseEntity<Resource> gatewaySpec() {
        return resource("mop-gateway-api-specification.yml", YAML, "mop-gateway-api-specification.yml");
    }

    @GetMapping("/specs/funil.yml")
    public ResponseEntity<Resource> funnelSpec() {
        return resource("swagger/consent-funnel/consent-funnel.yml", YAML, "consent-funnel.yml");
    }

    private static ResponseEntity<Resource> resource(String classpath, MediaType contentType, String filename) {
        ClassPathResource body = new ClassPathResource(classpath);
        if (!body.exists()) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok()
                .contentType(contentType)
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" + filename + "\"")
                .body(body);
    }
}
