package br.com.opin.mopclient.gateway.interfaces.controller;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class OpenApiRedocControllerTest {

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new OpenApiRedocController()).build();
    }

    @Test
    @DisplayName("GET /docs returns ReDoc HTML")
    void redocPage() throws Exception {
        mockMvc.perform(get("/docs").accept(MediaType.TEXT_HTML))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_HTML))
                .andExpect(content().string(containsString("redoc.standalone.js")))
                .andExpect(content().string(containsString("specs/gateway.yml")));
    }

    @Test
    @DisplayName("GET /docs/specs/gateway.yml returns the gateway OpenAPI")
    void gatewaySpec() throws Exception {
        mockMvc.perform(get("/docs/specs/gateway.yml"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("MOP Client API")))
                .andExpect(content().string(containsString("2.0.0")))
                .andExpect(content().string(containsString("/data")));
    }

    @Test
    @DisplayName("GET /docs/specs/funil.yml returns the funnel OpenAPI")
    void funnelSpec() throws Exception {
        mockMvc.perform(get("/docs/specs/funil.yml"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("consentId")));
    }
}
