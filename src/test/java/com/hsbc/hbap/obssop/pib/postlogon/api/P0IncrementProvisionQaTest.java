package com.hsbc.hbap.obssop.pib.postlogon.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hsbc.hbap.obssop.pib.postlogon.api.config.ApiKeyFilter;
import com.hsbc.hbap.obssop.pib.service.domain.profile.ChannelBankMappingRepository;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * QA-owned independent regression for P0-1 provisioning: repeated calls, idempotent
 * first step, full rollback with the provision failure shape, gate combinations and
 * the historical namespace_name=AMH client sample verdict.
 *
 * <p>Every assertion follows Arrange-Act-Assert and uses only unique generated data so
 * tests stay independent and idempotent against the shared in-memory H2 database.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestPropertySource(properties = "pib.write.api-key=qa-provision-key-7c21")
class P0IncrementProvisionQaTest {

    private static final String API_KEY = "qa-provision-key-7c21";
    private static final String[] TABLES = {
            "pib_channel_bank_mapping", "pib_customer_profile", "pib_account",
            "pib_account_package", "pib_nickname_rule", "pib_business_journal"
    };

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private ChannelBankMappingRepository mappingRepository;

    @Test
    void fourConsecutiveProvisionsNeverConflictAndScenarioCardsAreComplete() throws Exception {
        // Arrange: record the seed row counts of all six tables.
        Map<String, Integer> before = counts();

        // Act + Assert: three HBAP calls plus one HASE call with identical parameters.
        for (int i = 0; i < 3; i++) {
            assertCompleteCard(provision("{\"channel\":\"HBAP\"}", 201), "HBAP", "0004", "HBAP");
        }
        assertCompleteCard(provision("{\"channel\":\"HASE\"}", 201), "HASE", "0024", "HASE");

        // Step 1 is idempotent (REUSED), so the mapping table stays at its seed size.
        Map<String, Integer> after = counts();
        for (int i = 1; i < TABLES.length; i++) {
            assertTrue(after.get(TABLES[i]) > before.get(TABLES[i]),
                    "No rows added to " + TABLES[i]);
        }
        assertEquals(before.get(TABLES[0]), after.get(TABLES[0]));
    }

    @Test
    void emptyBodyDefaultsToHbapAndStepOneIsIdempotent() throws Exception {
        JsonNode card = provision("{}", 201);
        assertCompleteCard(card, "HBAP", "0004", "HBAP");
        assertEquals("REUSED", card.get("steps").get(0).get("code").asText());
        long reusedId = card.get("steps").get(0).get("id").asLong();
        JsonNode second = provision(null, 201);
        assertEquals("REUSED", second.get("steps").get(0).get("code").asText());
        assertEquals(reusedId, second.get("steps").get(0).get("id").asLong());
    }

    @Test
    void ensureMappingCoversCreatedReusedAndCorrectedStates() throws Exception {
        // Arrange: corrupt the seeded HBAP mapping so the orchestrator must correct it.
        jdbcTemplate.update("UPDATE pib_channel_bank_mapping SET bank_number = '0002', enabled = 'N' "
                + "WHERE channel = 'HBAP' AND namespace_name = 'HBAP'");
        JsonNode corrected = provision("{\"channel\":\"HBAP\"}", 201);
        assertEquals("CORRECTED", corrected.get("steps").get(0).get("code").asText());
        Map<String, Object> row = jdbcTemplate.queryForMap(
                "SELECT bank_number, enabled FROM pib_channel_bank_mapping "
                        + "WHERE channel = 'HBAP' AND namespace_name = 'HBAP'");
        assertEquals("0004", String.valueOf(row.get("bank_number")));
        assertEquals("Y", String.valueOf(row.get("enabled")));
        assertEquals("0004", mappingRepository.findBankNumber("HBAP").orElse(null));

        // Arrange: remove the mapping entirely so step 1 must insert it.
        jdbcTemplate.update("DELETE FROM pib_channel_bank_mapping "
                + "WHERE channel = 'HBAP' AND namespace_name = 'HBAP'");
        JsonNode created = provision("{\"channel\":\"HBAP\"}", 201);
        assertEquals("CREATED", created.get("steps").get(0).get("code").asText());
        assertTrue(created.get("steps").get(0).get("id").asLong() > 0);

        // Arrange: the recreated row is now reusable.
        JsonNode reused = provision("{}", 201);
        assertEquals("REUSED", reused.get("steps").get(0).get("code").asText());
    }

    @Test
    void invalidChannelReturnsFailedStepAndCompletedStepsAndRollsBackAllSixTables() throws Exception {
        Map<String, Integer> before = counts();
        JsonNode error = provision("{\"channel\":\"UNKNOWN\"}", 400);
        assertEquals("INVALID_REQUEST", error.get("code").asText());
        assertEquals(0, error.get("failedStep").asInt());
        assertEquals(0, error.get("completedSteps").size());
        assertTrue(error.get("requestId").asText().startsWith("PRV-"));
        assertEquals("INVALID_ENUM", error.get("fieldErrors").get(0).get("code").asText());
        assertEquals(error.get("fieldErrors").size(), error.get("errors").size());
        assertEquals(before, counts(), "provision failure must not leave half a customer");
        String raw = error.toString();
        assertFalse(raw.contains("SELECT ") || raw.contains("INSERT ") || raw.contains("SQLException"),
                "failure body must not leak SQL");
    }

    @Test
    void writeGateMatrixCoversAllWriteFamiliesAndLeavesReadsOpen() throws Exception {
        long journalId = jdbcTemplate.queryForObject(
                "SELECT MIN(id) FROM pib_business_journal", Long.class);
        assertEquals(401, mockMvc.perform(post("/api/scenarios/provision")
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andReturn().getResponse().getStatus());
        assertGateError(post("/api/scenarios/provision")
                .contentType(MediaType.APPLICATION_JSON).content("{}")
                .header(ApiKeyFilter.API_KEY_HEADER, "wrong-key"), 401, "UNAUTHORIZED");
        assertGateError(put("/api/tables/pib_business_journal/" + journalId)
                .contentType(MediaType.APPLICATION_JSON).content("{\"error_code\":\"X\"}")
                .header(ApiKeyFilter.API_KEY_HEADER, "wrong-key"), 401, "UNAUTHORIZED");
        assertGateError(delete("/api/tables/pib_business_journal/" + journalId)
                .header(ApiKeyFilter.API_KEY_HEADER, "wrong-key"), 401, "UNAUTHORIZED");
        assertGateError(post("/api/create/customer-profile")
                .contentType(MediaType.APPLICATION_JSON).content("{}")
                .header(ApiKeyFilter.API_KEY_HEADER, "wrong-key"), 401, "UNAUTHORIZED");

        for (MockHttpServletRequest request : List.of(
                new MockHttpServletRequest("POST", "/api/scenarios/provision"),
                new MockHttpServletRequest("PUT", "/api/tables/pib_account/1"),
                new MockHttpServletRequest("DELETE", "/api/tables/pib_account/1"),
                new MockHttpServletRequest("POST", "/api/create/account"))) {
            MockHttpServletResponse response = new MockHttpServletResponse();
            new ApiKeyFilter("").doFilter(request, response, (req, res) -> { });
            assertEquals(503, response.getStatus(), request.getMethod() + " " + request.getRequestURI());
            assertTrue(response.getContentAsString().contains("WRITE_API_DISABLED"));
            assertTrue(ApiKeyFilter.isWritePath(request));
        }
        assertFalse(ApiKeyFilter.isWritePath(
                new MockHttpServletRequest("GET", "/api/tables/pib_account")));
        assertFalse(ApiKeyFilter.isWritePath(
                new MockHttpServletRequest("GET", "/api/diagnostics/error-codes")));

        assertEquals("OK", json(get("/api/tables/pib_account"), 200).get("code").asText());
        assertEquals("OK", json(get("/api/tables/pib_account/1"), 200).get("code").asText());
        assertEquals("OK", json(get("/api/diagnostics/error-codes"), 200).get("code").asText());
    }

    @Test
    void errorBodiesUseCreateApiShapeUnderAllThreeNewApiFamilies() throws Exception {
        JsonNode scenario = provision("{\"channel\":\"UNKNOWN\"}", 400);
        for (String field : Arrays.asList("code", "message", "fieldErrors", "errors",
                "requestId", "failedStep", "completedSteps")) {
            assertTrue(scenario.has(field), "provision error missing " + field);
        }
        JsonNode table = json(get("/api/tables/pib_account?sort=id:DOWN"), 400);
        assertEquals("INVALID_REQUEST", table.get("code").asText());
        assertTrue(table.has("fieldErrors") && table.has("errors"));
        assertEquals(table.get("fieldErrors").size(), table.get("errors").size());
        JsonNode dictionary = json(get("/api/diagnostics/error-codes?code=UNKNOWN"), 404);
        assertEquals("NOT_FOUND", dictionary.get("code").asText());
        assertTrue(dictionary.has("fieldErrors") && dictionary.has("errors"));
        assertFalse(dictionary.toString().contains("stackTrace"));
    }

    @Test
    void historicalAmhNamespaceSampleIsAcceptedAndDoesNotChangeLogonResolution() throws Exception {
        // Arrange/Act: exact body of the historical "Create Channel Bank Mapping" sample.
        String historicalBody = "{\"channel\":\"HASE\",\"bank_number\":\"0004\","
                + "\"namespace_name\":\"AMH\",\"enabled\":\"N\"}";
        JsonNode created = json(post("/api/create/channel-bank-mapping")
                .header(ApiKeyFilter.API_KEY_HEADER, API_KEY)
                .contentType(MediaType.APPLICATION_JSON)
                .content(historicalBody), 201);
        assertEquals("CREATED", created.get("code").asText());
        assertEquals("AMH", created.get("data").get("namespace_name").asText());
        assertEquals("N", created.get("data").get("enabled").asText());
        assertFalse(created.toString().contains("HBAP_RQ400"));
        assertFalse(created.toString().contains("Unsupported nameSpaceName"));

        // Assert: the disabled row does not alter the enabled channel -> bank/namespace chain.
        assertEquals("0024", mappingRepository.findBankNumber("HASE").orElse(null));
        assertEquals("HASE", mappingRepository.findAllowedNamespace("HASE").orElse(null));
        assertEquals("0004", mappingRepository.findBankNumber("HBAP").orElse(null));
        JsonNode logon = json(post("/v1/customer-logon")
                .contentType(MediaType.APPLICATION_JSON)
                .headers(headers(TestHeaders.hase()))
                .content(TestHeaders.body("E100000002", "HASE")), 201);
        assertEquals(200, logon.get("accounts").size());
    }

    private void assertCompleteCard(JsonNode card, String channel, String bank, String namespace)
            throws Exception {
        assertEquals("PROVISIONED", card.get("code").asText());
        assertEquals(channel, card.get("channel").asText());
        assertEquals(bank, card.get("bankNumber").asText());
        assertEquals(namespace, card.get("nameSpaceName").asText());
        assertTrue(card.get("requestId").asText().startsWith("PRV-"));
        assertTrue(card.get("permEid").asText().matches("^E[0-9]{9}$"));
        assertTrue(card.get("curlSample").asText().contains("<SET_PIB_WRITE_API_KEY>"));
        JsonNode steps = card.get("steps");
        assertEquals(6, steps.size());
        for (int i = 0; i < 6; i++) {
            assertEquals(i + 1, steps.get(i).get("step").asInt());
            assertEquals(TABLES[i], steps.get(i).get("table").asText());
            assertTrue(steps.get(i).get("success").asBoolean());
            assertTrue(steps.get(i).get("id").asLong() > 0);
        }
        assertTrue(List.of("CREATED", "REUSED", "CORRECTED")
                .contains(steps.get(0).get("code").asText()));
        for (int i = 1; i < 6; i++) {
            assertEquals("CREATED", steps.get(i).get("code").asText());
        }
        JsonNode logon = card.get("logonSample");
        assertEquals("POST", logon.get("method").asText());
        assertEquals("/v1/customer-logon", logon.get("url").asText());
        assertEquals(namespace, logon.get("body").get("nameSpaceName").asText());
        assertEquals(card.get("permEid").asText(), logon.get("body").get("permEid").asText());
        assertTrue(logon.get("curl").asText().contains("/v1/customer-logon"));
        JsonNode postman = card.get("postmanSample");
        assertNotNull(postman.get("headers"));
        assertEquals(namespace, postman.get("body").get("nameSpaceName").asText());

        String permEid = card.get("permEid").asText();
        Integer activeAccounts = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM pib_account WHERE perm_eid = ? AND bank_number = ? "
                        + "AND account_status = 'ACTIVE' AND profile_account_status IS NULL",
                Integer.class, permEid, bank);
        assertTrue(activeAccounts != null && activeAccounts >= 5, "account batch must be >= 5");
        Integer packages = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM pib_account_package WHERE perm_eid = ? "
                        + "AND package_status = 'ACTIVE'", Integer.class, permEid);
        assertEquals(1, packages);
        Integer journals = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM pib_business_journal WHERE request_id = ? AND perm_eid = ?",
                Integer.class, card.get("requestId").asText(), permEid);
        assertEquals(1, journals);
        assertFalse(card.toString().contains("PBE5028"));
        assertFalse(card.toString().contains("PBE5811"));
        assertFalse(card.toString().contains("PKG_DEFAULT"));
    }

    private void assertGateError(MockHttpServletRequestBuilder builder, int status, String code)
            throws Exception {
        JsonNode body = json(builder, status);
        assertEquals(code, body.get("code").asText());
    }

    private JsonNode provision(String body, int expectedStatus) throws Exception {
        MockHttpServletRequestBuilder builder = post("/api/scenarios/provision")
                .header(ApiKeyFilter.API_KEY_HEADER, API_KEY)
                .contentType(MediaType.APPLICATION_JSON);
        if (body != null) {
            builder.content(body);
        }
        return json(builder, expectedStatus);
    }

    private JsonNode json(MockHttpServletRequestBuilder builder, int expectedStatus) throws Exception {
        MvcResult result = mockMvc.perform(builder).andReturn();
        assertEquals(expectedStatus, result.getResponse().getStatus(),
                "unexpected status, body=" + result.getResponse().getContentAsString());
        return objectMapper.readTree(result.getResponse().getContentAsString());
    }

    private Map<String, Integer> counts() {
        Map<String, Integer> result = new LinkedHashMap<>();
        for (String table : TABLES) {
            result.put(table, jdbcTemplate.queryForObject("SELECT COUNT(*) FROM " + table, Integer.class));
        }
        return result;
    }

    private static org.springframework.http.HttpHeaders headers(Map<String, String> source) {
        org.springframework.http.HttpHeaders result = new org.springframework.http.HttpHeaders();
        source.forEach(result::set);
        return result;
    }
}
