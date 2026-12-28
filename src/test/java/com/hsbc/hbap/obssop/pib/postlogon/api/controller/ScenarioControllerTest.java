package com.hsbc.hbap.obssop.pib.postlogon.api.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hsbc.hbap.obssop.pib.postlogon.api.config.ApiKeyFilter;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

/** End-to-end coverage of the six-step scenario orchestrator against H2 MySQL mode. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles({"test", "ikp-sct"})
@TestPropertySource(properties = "pib.write.api-key=local-test-fake-key-9f3a")
class ScenarioControllerTest {

    private static final String API_KEY = "local-test-fake-key-9f3a";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void provisionReturnsSixSuccessfulStepsAndQueryableRequestId() throws Exception {
        JsonNode card = provision("HBAP", 201);
        assertEquals("PROVISIONED", card.get("code").asText());
        assertEquals("0004", card.get("bankNumber").asText());
        assertEquals("HBAP", card.get("nameSpaceName").asText());
        assertTrue(card.get("requestId").asText().startsWith("PRV-"));
        assertTrue(card.get("permEid").asText().matches("^E[0-9]{9}$"));
        JsonNode steps = card.get("steps");
        assertEquals(6, steps.size());
        String[] tables = {"pib_channel_bank_mapping", "pib_customer_profile", "pib_account",
                "pib_account_package", "pib_nickname_rule", "pib_business_journal"};
        for (int i = 0; i < 6; i++) {
            assertEquals(i + 1, steps.get(i).get("step").asInt());
            assertEquals(tables[i], steps.get(i).get("table").asText());
            assertTrue(steps.get(i).get("success").asBoolean());
            assertTrue(steps.get(i).get("id").asLong() > 0);
        }
        assertEquals("REUSED", steps.get(0).get("code").asText());
        for (int i = 1; i < 6; i++) {
            assertEquals("CREATED", steps.get(i).get("code").asText());
        }
        Integer journals = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM pib_business_journal WHERE request_id = ?",
                Integer.class, card.get("requestId").asText());
        assertEquals(1, journals);
        Integer accounts = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM pib_account WHERE perm_eid = ? AND account_status = 'ACTIVE' "
                        + "AND profile_account_status IS NULL", Integer.class, card.get("permEid").asText());
        assertTrue(accounts != null && accounts >= 5);
        assertTrue(card.get("curlSample").asText().contains("<SET_PIB_WRITE_API_KEY>"));
    }

    @Test
    void threeConsecutiveCallsNeverReturn409AndHaseUses0024() throws Exception {
        for (int i = 0; i < 3; i++) {
            assertEquals("PROVISIONED", provision("HBAP", 201).get("code").asText());
        }
        JsonNode hase = provision("HASE", 201);
        assertEquals("0024", hase.get("bankNumber").asText());
        assertEquals("HASE", hase.get("nameSpaceName").asText());
        assertEquals(6, hase.get("steps").size());
        assertFalse(hase.toString().contains("PBE5028"));
        assertFalse(hase.toString().contains("PKG_DEFAULT"));
    }

    @Test
    void logonSampleIsDirectlyExecutableForBothChannelGroups() throws Exception {
        assertLogonFromCard(provision("HBAP", 201), 200);
        assertLogonFromCard(provision("HASE", 201), 201);
    }

    @Test
    void invalidChannelReturns400FieldErrorsAndRollsBackAllTables() throws Exception {
        int profiles = rowCount("pib_customer_profile");
        int accounts = rowCount("pib_account");
        JsonNode error = provision("UNKNOWN", 400);
        assertEquals("INVALID_REQUEST", error.get("code").asText());
        assertEquals("INVALID_ENUM", error.get("fieldErrors").get(0).get("code").asText());
        assertEquals(profiles, rowCount("pib_customer_profile"));
        assertEquals(accounts, rowCount("pib_account"));
    }

    @Test
    void writeGateCoversProvisionWhileReadsStayOpen() throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();
        new ApiKeyFilter("").doFilter(postRequest(), response, (req, res) -> { });
        assertEquals(503, response.getStatus());
        assertTrue(response.getContentAsString().contains("WRITE_API_DISABLED"));

        mockMvc.perform(post("/api/scenarios/provision")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"channel\":\"HBAP\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));

        assertTrue(ApiKeyFilter.isWritePath(postRequest()));
        MockHttpServletRequest get = new MockHttpServletRequest("GET", "/api/tables/pib_account");
        assertFalse(ApiKeyFilter.isWritePath(get));
    }

    private void assertLogonFromCard(JsonNode card, int expectedStatus) throws Exception {
        JsonNode sample = card.get("logonSample");
        HttpHeaders headers = new HttpHeaders();
        sample.get("headers").fields().forEachRemaining(
                entry -> headers.set(entry.getKey(), entry.getValue().asText()));
        String body = objectMapper.writeValueAsString(
                objectMapper.convertValue(sample.get("body"), Map.class));
        MvcResult result = mockMvc.perform(post("/v1/customer-logon")
                        .contentType(MediaType.APPLICATION_JSON)
                        .headers(headers)
                        .content(body))
                .andExpect(status().is(expectedStatus))
                .andReturn();
        JsonNode response = objectMapper.readTree(result.getResponse().getContentAsString());
        assertEquals(200, response.get("accounts").size());
    }

    private JsonNode provision(String channel, int expectedStatus) throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        if (channel != null) {
            body.put("channel", channel);
        }
        MvcResult result = mockMvc.perform(post("/api/scenarios/provision")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header(ApiKeyFilter.API_KEY_HEADER, API_KEY)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().is(expectedStatus))
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString());
    }

    private static MockHttpServletRequest postRequest() {
        return new MockHttpServletRequest("POST", "/api/scenarios/provision");
    }

    private int rowCount(String table) {
        return jdbcTemplate.queryForObject("SELECT COUNT(*) FROM " + table, Integer.class);
    }
}
