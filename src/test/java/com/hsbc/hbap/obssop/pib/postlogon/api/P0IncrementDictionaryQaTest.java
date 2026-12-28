package com.hsbc.hbap.obssop.pib.postlogon.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hsbc.hbap.obssop.pib.postlogon.api.config.ApiKeyFilter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * QA-owned independent regression for P0-3: every one of the 22 dictionary rows is
 * cross-checked against addendum 5.1 (channel-split rows must not be merged), exact-code
 * lookup semantics, the four entry points of the shared reference-integrity component,
 * and the E6/E7 degradation paths that must survive the absence of hard checks.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestPropertySource(properties = "pib.write.api-key=qa-dict-key-8e35")
class P0IncrementDictionaryQaTest {

    private static final String API_KEY = "qa-dict-key-8e35";

    /** Exact transcription of docs/pib-postlogon-design-addendum.md 5.1, rows 1..22. */
    private static final String[][] MATRIX = {
            {"1", "CUSTOMER_NOT_FOUND", "PBE5028", "003", "003", "404", "404"},
            {"2", "CUSTOMER_NOT_FOUND（AMH）", "PBE5028", "003", null, "404", null},
            {"3", "CUSTOMER_NOT_FOUND（HASE）", "PBE5028", null, "003", null, "404"},
            {"4", "CUSTOMER_NOT_FOUND（HTTP）", "PBE5028", "003", "003", "404", "404"},
            {"5", "INVALID_DATA", "PBE5130", "463", "8L0", "400", "500"},
            {"6", "INVALID_DATA（AMH）", "PBE5130", "463", null, "400", null},
            {"7", "INVALID_DATA（HASE）", "PBE5130", null, "8L0", null, "500"},
            {"8", "DATABASE_ERROR", "PBE5813", "0B6", "8L1", "500", "500"},
            {"9", "DATABASE_ERROR（AMH）", "PBE5813", "0B6", null, "500", null},
            {"10", "DATABASE_ERROR（HASE）", "PBE5813", null, "8L1", null, "500"},
            {"11", "CUSTOMER_DELETED", "PBE5884", "300", "300", "200", "201"},
            {"12", "CUSTOMER_DELETED（AMH）", "PBE5884", "300", null, "200", null},
            {"13", "CUSTOMER_DELETED（HASE）", "PBE5884", null, "300", null, "201"},
            {"14", "CUSTOMER_SUSPENDED", "PBE5809", "300", "300", "200", "201"},
            {"15", "CUSTOMER_SUSPENDED（AMH）", "PBE5809", "300", null, "200", null},
            {"16", "CUSTOMER_SUSPENDED（HASE）", "PBE5809", null, "300", null, "201"},
            {"17", "CUSTOMER_ACCOUNT_ERROR", "PBE5811", "839", "8L4", "404", "404"},
            {"18", "CUSTOMER_ACCOUNT_ERROR（AMH）", "PBE5811", "839", null, "404", null},
            {"19", "CUSTOMER_ACCOUNT_ERROR（HASE）", "PBE5811", null, "8L4", null, "404"},
            {"20", "请求参数错误（HBAP/AMH）", "HBAP_RQ400", null, null, "400", null},
            {"21", "请求参数错误（HASE）", "HASE_CBI400", null, null, null, "400"},
            {"22", "未分类异常", "GENERAL_UNCLASSIFIED_EXCEPTION",
                    "HBAP-INTERNAL-ERROR", "HASE-INTERNAL-ERROR", "500", "500"}
    };

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void allTwentyTwoRowsMatchAddendumMatrixRowByRow() throws Exception {
        JsonNode body = json(get("/api/diagnostics/error-codes"), 200);
        assertEquals("OK", body.get("code").asText());
        assertEquals(22, body.get("total").asInt());
        assertEquals(22, body.get("items").size());
        for (int i = 0; i < MATRIX.length; i++) {
            String[] expected = MATRIX[i];
            JsonNode item = body.get("items").get(i);
            String label = "row #" + expected[0] + " " + expected[1];
            assertEquals(expected[1], item.get("logicalError").asText(), label + " logicalError");
            assertEquals(expected[2], item.get("internalCode").asText(), label + " internalCode");
            assertNullableText(item, "amhMapping", expected[3], label);
            assertNullableText(item, "haseMapping", expected[4], label);
            assertNullableInt(item, "amhHttp", expected[5], label);
            assertNullableInt(item, "haseHttp", expected[6], label);
            assertTrue(item.get("reason").asText().length() > 0, label + " reason");
            assertTrue(item.get("suggestion").asText().length() > 0, label + " suggestion");
            String messageId = expected[3] != null ? expected[3]
                    : (expected[4] != null ? expected[4] : "");
            String expectedBrc = (expected[2] + messageId)
                    .substring(0, Math.min(9, (expected[2] + messageId).length()));
            assertEquals(9, item.get("brc").asText().length(), label + " brc length");
            assertEquals(expectedBrc, item.get("brc").asText(), label + " brc");
        }
        assertEquals(4, countCode(body, "PBE5028"));
        for (String code : List.of("PBE5130", "PBE5813", "PBE5884", "PBE5809", "PBE5811")) {
            assertEquals(3, countCode(body, code), code + " must have three channel-split rows");
        }
        for (String code : List.of("HBAP_RQ400", "HASE_CBI400", "GENERAL_UNCLASSIFIED_EXCEPTION")) {
            assertEquals(1, countCode(body, code), code + " must have one row");
        }
    }

    @Test
    void exactCodeLookupIsTrimmedCaseSensitiveAndOpenWithoutKey() throws Exception {
        assertEquals(3, json(get("/api/diagnostics/error-codes?code=PBE5811"), 200)
                .get("total").asInt());
        assertEquals(4, json(get("/api/diagnostics/error-codes?code=PBE5028"), 200)
                .get("total").asInt());
        assertEquals(3, json(get("/api/diagnostics/error-codes").param("code", " PBE5811 "), 200)
                .get("total").asInt());
        assertEquals(1, json(get("/api/diagnostics/error-codes?code=GENERAL_UNCLASSIFIED_EXCEPTION"), 200)
                .get("total").asInt());
        assertEquals("NOT_FOUND", json(get("/api/diagnostics/error-codes?code=UNKNOWN"), 404)
                .get("code").asText());
        assertEquals("NOT_FOUND", json(get("/api/diagnostics/error-codes?code=pbe5811"), 404)
                .get("code").asText());
        assertEquals(22, json(get("/api/diagnostics/error-codes?code="), 200).get("total").asInt());
    }

    @Test
    void referenceComponentIsSharedByCreatePutDeleteAndOrchestrator() throws Exception {
        String suffix = String.valueOf(Math.floorMod(System.nanoTime(), 100000000L));
        Map<String, Integer> before = counts();

        // Entry 1/2/3: the six create endpoints call validator.validate then checker.validate.
        String orphan = "{\"account_id\":\"QAO" + suffix + "\",\"perm_eid\":\"E999999999\","
                + "\"bank_number\":\"0004\",\"product_type\":\"DEPOSIT\",\"account_status\":\"ACTIVE\"}";
        assertReferenceNotFound(post("/api/create/account").content(orphan));
        assertReferenceNotFound(post("/api/create/account-package").content(
                "{\"package_code\":\"QAOP" + suffix + "\",\"perm_eid\":\"E999999999\","
                        + "\"package_type\":\"B_MAIN\",\"package_status\":\"ACTIVE\"}"));
        assertReferenceNotFound(post("/api/create/business-journal").content(
                "{\"request_id\":\"qa-orphan-" + suffix + "\",\"perm_eid\":\"E999999999\","
                        + "\"channel\":\"HBAP\",\"event_type\":\"LOGON_SUCCESS\","
                        + "\"result_status\":\"SUCCESS\"}"));
        assertEquals("CREATED", json(post("/api/create/business-journal")
                .header(ApiKeyFilter.API_KEY_HEADER, API_KEY)
                .contentType(MediaType.APPLICATION_JSON)
                // Omitting perm_eid exercises the declared '' default; an explicit "" is
                // INVALID_FORMAT under the unchanged ColumnSpec pattern contract.
                .content("{\"request_id\":\"qa-empty-" + suffix + "\","
                        + "\"channel\":\"HBAP\",\"event_type\":\"LOGON_SUCCESS\","
                        + "\"result_status\":\"SUCCESS\"}"), 201).get("code").asText());

        // Entry 3 (PUT patch): completing the row from current state still rejects the orphan.
        long accountId = jdbcTemplate.queryForObject("SELECT MIN(id) FROM pib_account", Long.class);
        String original = jdbcTemplate.queryForObject(
                "SELECT perm_eid FROM pib_account WHERE id = ?", String.class, accountId);
        JsonNode patchError = json(put("/api/tables/pib_account/" + accountId)
                .header(ApiKeyFilter.API_KEY_HEADER, API_KEY)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"perm_eid\":\"E999999999\"}"), 400);
        assertEquals("REFERENCE_NOT_FOUND", patchError.get("fieldErrors").get(0).get("code").asText());
        assertEquals(original, jdbcTemplate.queryForObject(
                "SELECT perm_eid FROM pib_account WHERE id = ?", String.class, accountId));

        // Entry 4 (DELETE reverse reference): a profile with children cannot be removed.
        long parent = jdbcTemplate.queryForObject(
                "SELECT p.id FROM pib_customer_profile p "
                        + "WHERE EXISTS (SELECT 1 FROM pib_account a WHERE a.perm_eid = p.perm_eid "
                        + "AND a.bank_number = p.bank_number) ORDER BY p.id LIMIT 1", Long.class);
        JsonNode constraint = json(delete("/api/tables/pib_customer_profile/" + parent)
                .header(ApiKeyFilter.API_KEY_HEADER, API_KEY), 409);
        assertEquals("REFERENCE_CONSTRAINT", constraint.get("code").asText());

        // Entry 4 (provision): six ordered steps must all pass the same checker.
        JsonNode card = json(post("/api/scenarios/provision")
                .header(ApiKeyFilter.API_KEY_HEADER, API_KEY)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"channel\":\"HBAP\"}"), 201);
        assertEquals(6, card.get("steps").size());
        assertTrue(counts().get("pib_customer_profile") > before.get("pib_customer_profile"));
    }

    @Test
    void e6PackageDegradationAndE7EmptyGroupRetryPathsRemainReproducible() throws Exception {
        String suffix = String.valueOf(Math.floorMod(System.nanoTime(), 100000000L));
        // No hard check on package_code: the E6 "missing package" row is still insertable.
        JsonNode degraded = json(post("/api/create/account")
                .header(ApiKeyFilter.API_KEY_HEADER, API_KEY)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"account_id\":\"QAE" + suffix + "\",\"perm_eid\":\"E100000001\","
                        + "\"bank_number\":\"0004\",\"product_type\":\"DEPOSIT\","
                        + "\"account_status\":\"ACTIVE\",\"package_code\":\"MISSING_E6\"}"), 201);
        assertEquals("CREATED", degraded.get("code").asText());
        // No hard check on group_key: the E7 empty-nickname-group scenario stays insertable.
        JsonNode emptyGroup = json(post("/api/create/nickname-rule")
                .header(ApiKeyFilter.API_KEY_HEADER, API_KEY)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"group_key\":\"EMPTY_GROUP_HASE_" + suffix + "\",\"channel\":\"HASE\","
                        + "\"rule_template\":\"deposit.default\",\"default_package_code\":\"PKG_DEFAULT\"}"), 201);
        assertEquals("CREATED", emptyGroup.get("code").asText());

        JsonNode e6 = json(post("/v1/customer-logon")
                .contentType(MediaType.APPLICATION_JSON)
                .headers(headers(TestHeaders.hbap("HBAP")))
                .content(TestHeaders.body("E100000006", "HBAP")), 200);
        assertEquals(200, e6.get("accounts").size());
        JsonNode e7 = json(post("/v1/customer-logon")
                .contentType(MediaType.APPLICATION_JSON)
                .headers(headers(TestHeaders.hase()))
                .content(TestHeaders.body("E100000007", "HASE")), 201);
        assertEquals(200, e7.get("accounts").size());
    }

    private void assertReferenceNotFound(MockHttpServletRequestBuilder builder) throws Exception {
        JsonNode error = json(builder.header(ApiKeyFilter.API_KEY_HEADER, API_KEY)
                .contentType(MediaType.APPLICATION_JSON), 400);
        assertEquals("INVALID_REQUEST", error.get("code").asText());
        assertEquals("REFERENCE_NOT_FOUND", error.get("fieldErrors").get(0).get("code").asText());
        assertEquals("perm_eid", error.get("fieldErrors").get(0).get("field").asText());
        assertFalse(error.toString().contains("SELECT "));
    }

    private static void assertNullableText(JsonNode item, String field, String expected, String label) {
        if (expected == null) {
            assertTrue(item.get(field).isNull(), label + " " + field + " must be null");
        } else {
            assertEquals(expected, item.get(field).asText(), label + " " + field);
        }
    }

    private static void assertNullableInt(JsonNode item, String field, String expected, String label) {
        if (expected == null) {
            assertTrue(item.get(field).isNull(), label + " " + field + " must be null");
        } else {
            assertEquals(Integer.parseInt(expected), item.get(field).asInt(), label + " " + field);
        }
    }

    private static int countCode(JsonNode body, String code) {
        int count = 0;
        for (JsonNode item : body.get("items")) {
            if (code.equals(item.get("internalCode").asText())) {
                count++;
            }
        }
        return count;
    }

    private JsonNode json(MockHttpServletRequestBuilder builder, int expectedStatus) throws Exception {
        MvcResult result = mockMvc.perform(builder).andReturn();
        assertEquals(expectedStatus, result.getResponse().getStatus(),
                "unexpected status, body=" + result.getResponse().getContentAsString());
        return objectMapper.readTree(result.getResponse().getContentAsString());
    }

    private Map<String, Integer> counts() {
        Map<String, Integer> result = new LinkedHashMap<>();
        for (String table : List.of("pib_customer_profile", "pib_account",
                "pib_account_package", "pib_nickname_rule", "pib_business_journal")) {
            result.put(table, jdbcTemplate.queryForObject("SELECT COUNT(*) FROM " + table, Integer.class));
        }
        return result;
    }

    private static HttpHeaders headers(Map<String, String> source) {
        HttpHeaders result = new HttpHeaders();
        source.forEach(result::set);
        return result;
    }
}
