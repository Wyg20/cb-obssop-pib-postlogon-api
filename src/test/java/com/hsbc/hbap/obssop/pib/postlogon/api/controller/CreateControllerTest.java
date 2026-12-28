package com.hsbc.hbap.obssop.pib.postlogon.api.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hsbc.hbap.obssop.pib.postlogon.api.TestHeaders;
import com.hsbc.hbap.obssop.pib.postlogon.api.model.create.ColumnSpec;
import com.hsbc.hbap.obssop.pib.postlogon.api.model.create.CreateTableSpec;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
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

/** End-to-end tests for all six create endpoints against H2 in MySQL mode. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles({"test", "ikp-sct"})
@TestPropertySource(properties = "pib.write.api-key=local-test-fake-key-9f3a")
class CreateControllerTest {

    private static final String API_KEY = "local-test-fake-key-9f3a";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    void cleanRowsCreatedByTests() {
        jdbcTemplate.update("DELETE FROM pib_business_journal WHERE request_id LIKE 'create-%' OR id > 1000");
        jdbcTemplate.update("DELETE FROM pib_nickname_rule WHERE group_key LIKE 'E100000009%' OR id > 1000");
        jdbcTemplate.update("DELETE FROM pib_account_package WHERE perm_eid = 'E100000009' OR id > 1000");
        jdbcTemplate.update("DELETE FROM pib_account WHERE perm_eid = 'E100000009' OR id > 1000");
        jdbcTemplate.update("DELETE FROM pib_customer_profile WHERE perm_eid = 'E100000009' OR id > 1000");
        jdbcTemplate.update("DELETE FROM pib_channel_bank_mapping "
                + "WHERE (channel = 'HASE' AND namespace_name = 'AMH') OR id > 1000");
    }

    @Test
    void allSixTablesAcceptFullColumnBodiesAndReturnCommittedRow() throws Exception {
        for (CreateTableSpec spec : CreateTableSpec.values()) {
            Map<String, Object> body = fullBody(spec);
            JsonNode response = postJson(spec, body, 201);
            assertEquals("CREATED", response.get("code").asText());
            assertEquals(spec.getTable(), response.get("table").asText());
            long id = response.get("id").asLong();
            assertTrue(id > 0);
            JsonNode data = response.get("data");
            assertEquals(spec.getColumns().size(), data.size(), "data must contain every DB column for " + spec);
            for (ColumnSpec column : spec.getColumns()) {
                assertTrue(data.has(column.getName()), "Missing column " + column.getName());
            }
            Map<String, Object> dbRow = jdbcTemplate.queryForMap(
                    "SELECT * FROM " + spec.getTable() + " WHERE id = ?", id);
            assertEquals(dbRow.size(), data.size());
            for (String key : dbRow.keySet()) {
                String expected = dbString(dbRow.get(key));
                String actual = data.get(key).isNull() ? null : String.valueOf(asPlain(data.get(key)));
                if ("created_at".equals(key) || "updated_at".equals(key)) {
                    expected = expected == null ? null : java.time.LocalDateTime.parse(expected).toString();
                    actual = actual == null ? null : java.time.LocalDateTime.parse(actual).toString();
                }
                if (dbRow.get(key) instanceof BigDecimal dbDecimal && data.get(key).isNumber()) {
                    assertEquals(0, dbDecimal.compareTo(data.get(key).decimalValue()),
                            "Returned decimal differs from DB for " + spec + "." + key);
                } else {
                    assertEquals(expected, actual, "Returned data differs from DB for " + spec + "." + key);
                }
            }
        }
    }

    @Test
    void allSixTablesAcceptMinimalRequiredBodiesAndApplyDbDefaults() throws Exception {
        JsonNode mapping = postJson(CreateTableSpec.CHANNEL_BANK_MAPPING,
                minimalRequired(CreateTableSpec.CHANNEL_BANK_MAPPING), 201).get("data");
        assertEquals("Y", mapping.get("enabled").asText());
        assertNotNull(mapping.get("created_at"));

        JsonNode customer = postJson(CreateTableSpec.CUSTOMER_PROFILE,
                minimalRequired(CreateTableSpec.CUSTOMER_PROFILE), 201).get("data");
        assertEquals("R", customer.get("customer_status").asText());
        assertEquals("N", customer.get("channel_indicator").asText());
        assertEquals("Y", customer.get("registration_flag").asText());
        assertEquals("8", customer.get("registration_handler").asText());
        assertTrue(customer.get("suspend_start_date").isNull());
        assertTrue(customer.get("suspend_end_date").isNull());
        assertEquals("HK", customer.get("country_or_region_code").asText());
        assertNotNull(customer.get("updated_at"));

        JsonNode account = postJson(CreateTableSpec.ACCOUNT,
                minimalRequired(CreateTableSpec.ACCOUNT), 201).get("data");
        assertEquals("C", account.get("product_type_code").asText());
        assertEquals("HKD", account.get("currency").asText());
        assertEquals(0, new BigDecimal(account.get("balance").asText()).compareTo(BigDecimal.ZERO));
        assertTrue(account.get("profile_account_status").isNull());

        JsonNode pkg = postJson(CreateTableSpec.ACCOUNT_PACKAGE,
                minimalRequired(CreateTableSpec.ACCOUNT_PACKAGE), 201).get("data");
        assertEquals("HKD", pkg.get("reference_ccy_code").asText());
        assertEquals("", pkg.get("payload").asText());

        JsonNode rule = postJson(CreateTableSpec.NICKNAME_RULE,
                minimalRequired(CreateTableSpec.NICKNAME_RULE), 201).get("data");
        assertEquals("Y", rule.get("enabled").asText());
        assertEquals(0, rule.get("priority").asInt());

        JsonNode journal = postJson(CreateTableSpec.BUSINESS_JOURNAL,
                minimalRequired(CreateTableSpec.BUSINESS_JOURNAL), 201).get("data");
        assertEquals("", journal.get("perm_eid").asText());
        assertEquals(0, journal.get("duration_ms").asLong());
    }

    @Test
    void eachOfThe22RequiredFieldsReturns400FieldErrorsWithoutDbChange() throws Exception {
        int checked = 0;
        for (CreateTableSpec spec : CreateTableSpec.values()) {
            Map<String, Object> body = minimalRequired(spec);
            for (ColumnSpec column : spec.getColumns()) {
                if (!column.isRequired()) {
                    continue;
                }
                checked++;
                int before = rowCount(spec);
                Map<String, Object> missing = new LinkedHashMap<>(body);
                missing.remove(column.getName());
                JsonNode error = postJson(spec, missing, 400);
                assertEquals("INVALID_REQUEST", error.get("code").asText());
                assertFieldError(error, column.getName(), "REQUIRED");
                assertEquals(error.get("fieldErrors"), error.get("errors"));
                assertEquals(before, rowCount(spec));
            }
        }
        assertEquals(22, checked);
    }

    @Test
    void emptyAndMalformedBodiesReturn400BodyError() throws Exception {
        JsonNode error = postJson(CreateTableSpec.ACCOUNT, Map.of(), 400);
        assertFieldError(error, "body", "REQUIRED");
        MvcResult malformed = mockMvc.perform(post("/api/create/account")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("X-PIB-Api-Key", API_KEY)
                        .content("{invalid"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"))
                .andReturn();
        assertFieldError(objectMapper.readTree(malformed.getResponse().getContentAsString()), "body", "INVALID_TYPE");
    }

    @Test
    void invalidEnumsLengthsScalesFormatsAndDatesReturn400() throws Exception {
        Map<String, Object> mapping = minimalRequired(CreateTableSpec.CHANNEL_BANK_MAPPING);
        mapping.put("channel", "INVALID");
        mapping.put("bank_number", "12");
        assertFieldError(postJson(CreateTableSpec.CHANNEL_BANK_MAPPING, mapping, 400), "channel", "INVALID_ENUM");
        assertFieldError(postJson(CreateTableSpec.CHANNEL_BANK_MAPPING, mapping, 400), "bank_number", "INVALID_FORMAT");

        Map<String, Object> customer = minimalRequired(CreateTableSpec.CUSTOMER_PROFILE);
        customer.put("perm_eid", "E123");
        customer.put("customer_status", "UNKNOWN");
        customer.put("suspend_start_date", "2026-02-30");
        customer.put("created_at", "2026-12-26T18:30:00Z");
        JsonNode customerErrors = postJson(CreateTableSpec.CUSTOMER_PROFILE, customer, 400);
        assertFieldError(customerErrors, "perm_eid", "INVALID_FORMAT");
        assertFieldError(customerErrors, "customer_status", "INVALID_ENUM");
        assertFieldError(customerErrors, "suspend_start_date", "INVALID_DATE");
        assertFieldError(customerErrors, "created_at", "INVALID_DATETIME");

        Map<String, Object> account = minimalRequired(CreateTableSpec.ACCOUNT);
        account.put("currency", "hkd");
        account.put("balance", "1.234");
        account.put("account_id", "A".repeat(33));
        account.put("product_type", "PADDING");
        JsonNode accountErrors = postJson(CreateTableSpec.ACCOUNT, account, 400);
        assertFieldError(accountErrors, "currency", "INVALID_FORMAT");
        assertFieldError(accountErrors, "balance", "INVALID_SCALE");
        assertFieldError(accountErrors, "account_id", "INVALID_LENGTH");
        assertFieldError(accountErrors, "product_type", "INVALID_ENUM");

        Map<String, Object> negativeBalance = minimalRequired(CreateTableSpec.ACCOUNT);
        negativeBalance.put("balance", -1);
        assertFieldError(postJson(CreateTableSpec.ACCOUNT, negativeBalance, 400), "balance", "INVALID_RANGE");

        Map<String, Object> journal = minimalRequired(CreateTableSpec.BUSINESS_JOURNAL);
        journal.put("result_status", "PIB000");
        journal.put("duration_ms", -5);
        JsonNode journalErrors = postJson(CreateTableSpec.BUSINESS_JOURNAL, journal, 400);
        assertFieldError(journalErrors, "result_status", "INVALID_ENUM");
        assertFieldError(journalErrors, "duration_ms", "INVALID_RANGE");
    }

    @Test
    void unsupportedContentTypeOnCreateReturns415WithoutDbChange() throws Exception {
        int before = rowCount(CreateTableSpec.CUSTOMER_PROFILE);
        MvcResult result = mockMvc.perform(post("/api/create/customer-profile")
                        .contentType(MediaType.TEXT_PLAIN)
                        .header("X-PIB-Api-Key", API_KEY)
                        .content("{\"perm_eid\":\"E100000015\",\"bank_number\":\"0004\",\"customer_status\":\"R\"}"))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"))
                .andExpect(jsonPath("$.fieldErrors[0].field").value("Content-Type"))
                .andExpect(jsonPath("$.fieldErrors[0].code").value("INVALID_TYPE"))
                .andReturn();
        JsonNode body = objectMapper.readTree(result.getResponse().getContentAsString());
        assertEquals(body.get("fieldErrors"), body.get("errors"));
        assertEquals(before, rowCount(CreateTableSpec.CUSTOMER_PROFILE));
    }

    @Test
    void unknownFieldAndInvalidIdReturn400() throws Exception {
        Map<String, Object> body = minimalRequired(CreateTableSpec.NICKNAME_RULE);
        body.put("id", "not-a-number");
        body.put("unknown_col", 1);
        JsonNode error = postJson(CreateTableSpec.NICKNAME_RULE, body, 400);
        assertFieldError(error, "unknown_col", "UNKNOWN_FIELD");
        assertFieldError(error, "id", "INVALID_TYPE");
    }

    @Test
    void explicitIdAndTimestampsAreStoredVerbatim() throws Exception {
        jdbcTemplate.update("INSERT INTO pib_customer_profile "
                + "(perm_eid, bank_number, customer_status) VALUES ('E100000009', '0004', 'R')");
        Map<String, Object> body = minimalRequired(CreateTableSpec.ACCOUNT_PACKAGE);
        body.put("id", 999901L);
        body.put("created_at", "2026-12-26 18:30:00");
        JsonNode data = postJson(CreateTableSpec.ACCOUNT_PACKAGE, body, 201).get("data");
        assertEquals(999901, data.get("id").asLong());
        assertEquals("2026-12-26T18:30:00", data.get("created_at").asText());
    }

    @Test
    void duplicateUniqueKeysAndDuplicateExplicitIdReturn409WithoutDbChange() throws Exception {
        List<Map.Entry<CreateTableSpec, Map<String, Object>>> cases = new ArrayList<>();
        for (CreateTableSpec spec : List.of(
                CreateTableSpec.CHANNEL_BANK_MAPPING, CreateTableSpec.CUSTOMER_PROFILE,
                CreateTableSpec.ACCOUNT, CreateTableSpec.ACCOUNT_PACKAGE, CreateTableSpec.NICKNAME_RULE)) {
            cases.add(Map.entry(spec, fullBody(spec)));
        }
        for (Map.Entry<CreateTableSpec, Map<String, Object>> entry : cases) {
            CreateTableSpec spec = entry.getKey();
            postJson(spec, entry.getValue(), 201);
            int before = rowCount(spec);
            JsonNode error = postJson(spec, entry.getValue(), 409);
            assertEquals("DUPLICATE_KEY", error.get("code").asText());
            assertTrue(error.get("uniqueKey") != null && !error.get("uniqueKey").isNull());
            assertEquals("Unique key violation: " + error.get("uniqueKey").asText(),
                    error.get("message").asText());
            assertEquals(before, rowCount(spec));
        }
        Map<String, Object> first = minimalRequired(CreateTableSpec.NICKNAME_RULE);
        first.put("id", 999902L);
        postJson(CreateTableSpec.NICKNAME_RULE, first, 201);
        Map<String, Object> second = minimalRequired(CreateTableSpec.NICKNAME_RULE);
        second.put("id", 999902L);
        second.put("group_key", "E100000009_HBAP_DIFF");
        JsonNode pkError = postJson(CreateTableSpec.NICKNAME_RULE, second, 409);
        assertEquals("PRIMARY", pkError.get("uniqueKey").asText());
    }

    @Test
    void createdCustomerAccountPackageAndNicknameRuleAreVisibleToReadApis() throws Exception {
        Map<String, Object> customer = minimalRequired(CreateTableSpec.CUSTOMER_PROFILE);
        customer.put("customer_status", "REGISTERED");
        postJson(CreateTableSpec.CUSTOMER_PROFILE, customer, 201);

        Map<String, Object> account = minimalRequired(CreateTableSpec.ACCOUNT);
        account.put("package_code", "PKG_E9");
        postJson(CreateTableSpec.ACCOUNT, account, 201);

        postJson(CreateTableSpec.ACCOUNT_PACKAGE, minimalRequired(CreateTableSpec.ACCOUNT_PACKAGE), 201);
        Map<String, Object> nicknameRule = minimalRequired(CreateTableSpec.NICKNAME_RULE);
        nicknameRule.put("default_package_code", "PKG_E9");
        nicknameRule.put("enabled", "Y");
        nicknameRule.put("priority", 10);
        postJson(CreateTableSpec.NICKNAME_RULE, nicknameRule, 201);

        HttpHeaders headers = new HttpHeaders();
        TestHeaders.hbap("HBAP").forEach(headers::set);
        mockMvc.perform(post("/v1/customer-logon")
                        .contentType(MediaType.APPLICATION_JSON)
                        .headers(headers)
                        .content(TestHeaders.body("E100000009", "HBAP")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("active"))
                .andExpect(jsonPath("$.accountCount").value(1))
                .andExpect(jsonPath("$.accounts[0].accountNumber").value("E9DEP001"));

        mockMvc.perform(post("/api/nicknames/queryNicknameByGroupKey")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"groupKey\":\"E100000009_HBAP\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.empty").value(false))
                .andExpect(jsonPath("$.rules[0].ruleTemplate").value("deposit.default"))
                .andExpect(jsonPath("$.rules[0].defaultPackageCode").value("PKG_E9"));
    }

    private JsonNode postJson(CreateTableSpec spec, Map<String, Object> body, int expectedStatus)
            throws Exception {
        MvcResult result = mockMvc.perform(post("/api/create" + spec.getPath())
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("X-PIB-Api-Key", API_KEY)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().is(expectedStatus))
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString());
    }

    private void assertFieldError(JsonNode response, String field, String code) {
        for (JsonNode error : response.get("fieldErrors")) {
            if (field.equals(error.get("field").asText())) {
                assertEquals(code, error.get("code").asText(), "Wrong code for field " + field);
                return;
            }
        }
        throw new AssertionError("Missing fieldError for " + field + " in " + response);
    }

    private int rowCount(CreateTableSpec spec) {
        return jdbcTemplate.queryForObject("SELECT COUNT(*) FROM " + spec.getTable(), Integer.class);
    }

    private Object asPlain(JsonNode node) {
        if (node.isNumber()) {
            return node.decimalValue();
        }
        return node.asText();
    }

    private String dbString(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof java.sql.Timestamp timestamp) {
            return timestamp.toLocalDateTime().toString();
        }
        if (value instanceof java.sql.Date date) {
            return date.toLocalDate().toString();
        }
        if (value instanceof BigDecimal decimal) {
            return decimal.toPlainString();
        }
        return String.valueOf(value);
    }

    private Map<String, Object> minimalRequired(CreateTableSpec spec) {
        Map<String, Object> body = new LinkedHashMap<>();
        switch (spec) {
            case CHANNEL_BANK_MAPPING -> body.putAll(Map.of(
                    "channel", "HASE", "bank_number", "0004", "namespace_name", "AMH"));
            case CUSTOMER_PROFILE -> body.putAll(Map.of(
                    "perm_eid", "E100000009", "bank_number", "0004", "customer_status", "REGISTERED"));
            case ACCOUNT -> body.putAll(Map.of(
                    "account_id", "E9DEP001", "perm_eid", "E100000009", "bank_number", "0004",
                    "product_type", "DEPOSIT", "account_status", "ACTIVE"));
            case ACCOUNT_PACKAGE -> body.putAll(Map.of(
                    "package_code", "PKG_E9", "perm_eid", "E100000009",
                    "package_type", "B_MAIN", "package_status", "ACTIVE"));
            case NICKNAME_RULE -> body.putAll(Map.of(
                    "group_key", "E100000009_HBAP", "channel", "HBAP", "rule_template", "deposit.default"));
            case BUSINESS_JOURNAL -> body.putAll(Map.of(
                    "request_id", "create-demo-0001", "channel", "HBAP",
                    "event_type", "LOGON_SUCCESS", "result_status", "SUCCESS"));
            default -> throw new IllegalStateException("Unhandled spec " + spec);
        }
        return body;
    }

    private Map<String, Object> fullBody(CreateTableSpec spec) {
        Map<String, Object> body = minimalRequired(spec);
        switch (spec) {
            case CHANNEL_BANK_MAPPING -> body.put("enabled", "N");
            case CUSTOMER_PROFILE -> {
                body.put("channel_indicator", "N");
                body.put("registration_flag", "Y");
                body.put("registration_handler", "8");
                body.put("suspend_start_date", "0000-00-00");
                body.put("suspend_end_date", null);
                body.put("internal_customer_number", "");
                body.put("specific_customer_indicator", "0");
                body.put("country_or_region_code", "HK");
                body.put("segment_codes", "  ");
                body.put("wmc_indicator", "N");
                body.put("post_reg_action_flag", "");
                body.put("related_flag", "N");
                body.put("created_at", "2026-12-26 18:30:00");
                body.put("updated_at", "2026-12-26T18:30:00");
            }
            case ACCOUNT -> {
                body.put("product_type_code", "C");
                body.put("account_type", "C");
                body.put("account_sub_type", "");
                body.put("account_portfolio_type", "");
                body.put("profile_account_status", null);
                body.put("channel_indicator", "N");
                body.put("specific_customer_indicator", "0");
                body.put("collateral_indicator", "");
                body.put("gw_indicator", "");
                body.put("tmd_code", "");
                body.put("activation_status", "1");
                body.put("currency", "HKD");
                body.put("balance", "1234.50");
                body.put("nickname", "E9 Deposit");
                body.put("related_flag", "N");
                body.put("package_code", "PKG_E9");
                body.put("group_number", "G009");
                body.put("reference_ccy_code", "HKD");
                body.put("portfolio_id", "");
                body.put("transaction_authority", "");
                body.put("self_name_flag", "Y");
                body.put("equity_flag", "N");
                body.put("transfer_fee_flag", "N");
                body.put("information_time_format_code", "");
                body.put("fi_product_description", "");
                body.put("display_order", 10);
                body.put("created_at", "2026-12-26 18:30:00");
            }
            case ACCOUNT_PACKAGE -> body.putAll(Map.of(
                    "group_number", "G009", "reference_ccy_code", "HKD",
                    "payload", "{\"tier\":\"E9\"}", "created_at", "2026-12-26 18:30:00"));
            case NICKNAME_RULE -> body.putAll(Map.of(
                    "default_package_code", "PKG_E9", "enabled", "Y", "priority", 10,
                    "created_at", "2026-12-26 18:30:00"));
            case BUSINESS_JOURNAL -> body.putAll(Map.of(
                    "perm_eid", "E100000009", "error_code", "",
                    "message_body", "ULGN demo created journal", "duration_ms", 0,
                    "created_at", "2026-12-26 18:30:00"));
            default -> throw new IllegalStateException("Unhandled spec " + spec);
        }
        return body;
    }
}
