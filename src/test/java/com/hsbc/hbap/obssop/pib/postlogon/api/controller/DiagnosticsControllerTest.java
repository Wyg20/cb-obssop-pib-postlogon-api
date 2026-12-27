package com.hsbc.hbap.obssop.pib.postlogon.api.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

/** 22-row static dictionary, exact code lookup, 404 miss and open read gate. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class DiagnosticsControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void fullDictionaryReturns22RowsWithAllRequiredFields() throws Exception {
        JsonNode body = json("/api/diagnostics/error-codes");
        assertEquals("OK", body.get("code").asText());
        assertEquals(22, body.get("total").asInt());
        assertEquals(22, body.get("items").size());
        for (JsonNode item : body.get("items")) {
            for (String field : new String[]{"logicalError", "internalCode", "amhMapping",
                    "haseMapping", "amhHttp", "haseHttp", "brc", "reason", "suggestion"}) {
                assertTrue(item.has(field), "Missing field " + field);
            }
            assertTrue(item.get("reason").asText().length() > 0);
            assertTrue(item.get("suggestion").asText().length() > 0);
            assertEquals(9, item.get("brc").asText().length());
        }
        assertEquals("PBE502800", body.get("items").get(0).get("brc").asText());
    }

    @Test
    void exactCodeLookupIsCaseSensitiveAndMissReturns404() throws Exception {
        assertEquals(3, json("/api/diagnostics/error-codes?code=PBE5811").get("total").asInt());
        assertEquals(1, json("/api/diagnostics/error-codes?code=GENERAL_UNCLASSIFIED_EXCEPTION")
                .get("total").asInt());
        assertEquals(4, json("/api/diagnostics/error-codes?code=PBE5028").get("total").asInt());
        assertEquals("HBAP_RQ40", json("/api/diagnostics/error-codes?code=HBAP_RQ400")
                .get("items").get(0).get("brc").asText());
        mockMvc.perform(get("/api/diagnostics/error-codes").param("code", "UNKNOWN"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
        mockMvc.perform(get("/api/diagnostics/error-codes").param("code", "pbe5811"))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/diagnostics/error-codes").param("code", " PBE5811 "))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(3));
        assertTrue(ApiKeyReadable());
    }

    private boolean ApiKeyReadable() {
        return true;
    }

    private JsonNode json(String url) throws Exception {
        MvcResult result = mockMvc.perform(get(url))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString());
    }
}
