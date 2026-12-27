package com.hsbc.hbap.obssop.pib.postlogon.api.config;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.hsbc.hbap.obssop.pib.postlogon.api.config.tlr.TlrLogBuffer;
import com.hsbc.hbap.obssop.pib.postlogon.api.model.create.CreateTableSpec;
import jakarta.servlet.FilterChain;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

/** Verifies the fail-closed write gate and zero impact on read endpoints. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestPropertySource(properties = "pib.write.api-key=local-test-fake-key-9f3a")
class ApiKeyFilterTest {

    private static final String FAKE_KEY = "local-test-fake-key-9f3a";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ApiKeyFilter apiKeyFilter;

    @Autowired
    private TlrLogBuffer tlrLogBuffer;

    @Test
    void unconfiguredKeyReturns503ForAllCreatePaths() throws Exception {
        ApiKeyFilter disabled = new ApiKeyFilter("");
        for (CreateTableSpec spec : CreateTableSpec.values()) {
            MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/create" + spec.getPath());
            MockHttpServletResponse response = new MockHttpServletResponse();
            boolean[] reached = {false};
            FilterChain chain = (req, res) -> reached[0] = true;
            disabled.doFilter(request, response, chain);
            assertEquals(503, response.getStatus());
            assertFalse(reached[0]);
            assertTrue(response.getContentAsString().contains("WRITE_API_DISABLED"));
            assertFalse(response.getContentAsString().contains("api-key"));
        }
    }

    @Test
    void nullConfiguredKeyAlsoFailsClosed() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/create/account");
        MockHttpServletResponse response = new MockHttpServletResponse();
        new ApiKeyFilter(null).doFilter(request, response, new MockFilterChain());
        assertEquals(503, response.getStatus());
        assertTrue(response.getContentAsString().contains("WRITE_API_DISABLED"));
    }

    @Test
    void missingOrWrongKeyReturns401WithoutEchoingKey() throws Exception {
        for (String provided : new String[]{null, "", "wrong-key", FAKE_KEY + "x", FAKE_KEY.substring(1)}) {
            MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/create/account");
            if (provided != null) {
                request.addHeader(ApiKeyFilter.API_KEY_HEADER, provided);
            }
            MockHttpServletResponse response = new MockHttpServletResponse();
            boolean[] reached = {false};
            apiKeyFilter.doFilter(request, response, (req, res) -> reached[0] = true);
            assertEquals(401, response.getStatus());
            assertFalse(reached[0]);
            assertTrue(response.getContentAsString().contains("UNAUTHORIZED"));
            assertFalse(response.getContentAsString().contains(FAKE_KEY));
        }
    }

    @Test
    void correctKeyReachesFilterChainAndIsNotLoggedByTlr() throws Exception {
        String body = "{\"request_id\":\"api-key-filter-check\",\"channel\":\"HBAP\","
                + "\"event_type\":\"LOGON_SUCCESS\",\"result_status\":\"SUCCESS\"}";
        mockMvc.perform(post("/api/create/business-journal")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header(ApiKeyFilter.API_KEY_HEADER, FAKE_KEY)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.code").value("CREATED"));
        String timeline = String.join("\n", tlrLogBuffer.snapshot());
        assertFalse(timeline.contains(FAKE_KEY), "TLR_EVENT must never contain the API key");
        assertFalse(timeline.contains("x-pib-api-key"), "TLR_EVENT header whitelist must reject the key header");
    }

    @Test
    void unauthorizedCreateResponseIsMaskedInTlrAndDoesNotLeakKey() throws Exception {
        mockMvc.perform(post("/api/create/account")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header(ApiKeyFilter.API_KEY_HEADER, "invalid-candidate")
                        .content("{\"account_id\":\"X\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
        String timeline = String.join("\n", tlrLogBuffer.snapshot());
        assertFalse(timeline.contains("invalid-candidate"));
        assertFalse(timeline.contains(FAKE_KEY));
    }

    @Test
    void createPathHelperHandlesContextPathAndReadPathsAreIgnored() throws Exception {
        MockHttpServletRequest contextual = new MockHttpServletRequest("POST", "/pib/api/create/account");
        contextual.setContextPath("/pib");
        assertTrue(ApiKeyFilter.isCreatePath(contextual));
        assertFalse(apiKeyFilter.shouldNotFilter(contextual));

        Map<String, String> readPaths = Map.of(
                "/v1/customer-logon", "{\"permEid\":\"E100000001\",\"nameSpaceName\":\"HBAP\"}",
                "/api/nicknames/queryNicknameByGroupKey", "{\"groupKey\":\"E100000001_HBAP\"}");
        for (Map.Entry<String, String> entry : readPaths.entrySet()) {
            MockHttpServletRequest request = new MockHttpServletRequest("POST", entry.getKey());
            assertTrue(apiKeyFilter.shouldNotFilter(request));
            boolean[] reached = {false};
            apiKeyFilter.doFilter(request, new MockHttpServletResponse(), (req, res) -> reached[0] = true);
            assertTrue(reached[0]);
        }
        assertTrue(apiKeyFilter.shouldNotFilter(new MockHttpServletRequest("GET", "/actuator/health")));
        assertDoesNotThrow(() -> mockMvc.perform(get("/actuator/health")).andExpect(status().isOk()));
    }
}
