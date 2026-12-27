package com.hsbc.hbap.obssop.pib.postlogon.api.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hsbc.hbap.obssop.pib.postlogon.api.config.ApiKeyFilter;
import com.hsbc.hbap.obssop.pib.postlogon.api.model.create.CreateTableSpec;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

/** Six tables x four endpoints, whitelist/injection cases and the write gate matrix. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestPropertySource(properties = "pib.write.api-key=local-test-fake-key-9f3a")
class TableControllerTest {

    private static final String API_KEY = "local-test-fake-key-9f3a";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    void ensureJournalSeedRow() {
        Integer existing = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM pib_business_journal", Integer.class);
        if (existing == null || existing == 0) {
            jdbcTemplate.update("INSERT INTO pib_business_journal "
                    + "(request_id, perm_eid, channel, event_type, result_status) "
                    + "VALUES ('table-crud-seed', '', 'HBAP', 'LOGON_SUCCESS', 'SUCCESS')");
        }
    }

    @Test
    void allSixTablesExposeListDetailUpdateAndDelete() throws Exception {
        for (CreateTableSpec spec : CreateTableSpec.values()) {
            JsonNode list = json(get("/api/tables/" + spec.getTable() + "?page=1&size=2"), 200);
            assertEquals("OK", list.get("code").asText());
            assertEquals(spec.getTable(), list.get("table").asText());
            assertTrue(list.get("total").asLong() > 0);
            assertTrue(list.get("items").size() <= 2);
            long id = list.get("items").get(0).get("id").asLong();
            JsonNode detail = json(get("/api/tables/" + spec.getTable() + "/" + id), 200);
            assertEquals("OK", detail.get("code").asText());
            assertEquals(spec.getColumns().size(), detail.get("data").size());

            String writable = writableColumn(spec);
            JsonNode current = detail.get("data").get(writable);
            String value = current == null || current.isNull() ? "" : current.asText();
            Map<String, Object> patch = new LinkedHashMap<>();
            patch.put(writable, patchValue(spec, writable, value));
            JsonNode updated = json(put("/api/tables/" + spec.getTable() + "/" + id)
                    .header(ApiKeyFilter.API_KEY_HEADER, API_KEY)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(patch)), 200);
            assertEquals("UPDATED", updated.get("code").asText());
            assertEquals(id, updated.get("id").asLong());

            // Delete a row that no other row references; create an isolated one first.
            long isolatedId = insertIsolated(spec);
            JsonNode deleted = json(delete("/api/tables/" + spec.getTable() + "/" + isolatedId)
                    .header(ApiKeyFilter.API_KEY_HEADER, API_KEY), 200);
            assertEquals("DELETED", deleted.get("code").asText());
            assertEquals(0, countById(spec, isolatedId));
        }
    }

    @Test
    void pagingSortingFilteringAndInjectionAreHandledSafely() throws Exception {
        JsonNode filtered = json(get("/api/tables/pib_customer_profile"
                + "?page=1&size=3&sort=perm_eid:DESC&filter=customer_status=R"), 200);
        assertEquals(3, filtered.get("size").asInt());
        assertTrue(filtered.get("items").size() <= 3);
        assertError(get("/api/tables/pib_account?page=abc"), 400, "page", "INVALID_TYPE");
        assertError(get("/api/tables/pib_account?size=101"), 400, "size", "INVALID_RANGE");
        assertError(get("/api/tables/pib_account?sort=id;--:ASC"), 400, "sort", "UNKNOWN_FIELD");
        assertError(get("/api/tables/pib_account?sort=id:DOWN"), 400, "sort", "INVALID_ENUM");
        assertError(get("/api/tables/pib_account?filter=1=1"), 400, "filter", "UNKNOWN_FIELD");
        JsonNode injected = json(get("/api/tables/{table}", "pib_account; DROP TABLE pib_account"), 400);
        assertEquals("INVALID_REQUEST", injected.get("code").asText());
        assertEquals("UNKNOWN_FIELD", injected.get("fieldErrors").get(0).get("code").asText());
        assertTrue(count("pib_account") > 0);
    }

    @Test
    void putDuplicateKeyImmutableAutoColumnAnd404() throws Exception {
        long id = firstId("pib_customer_profile");
        long other = jdbcTemplate.queryForObject(
                "SELECT MIN(id) FROM pib_customer_profile WHERE perm_eid <> "
                        + "(SELECT perm_eid FROM pib_customer_profile WHERE id = ?)", Long.class, id);
        Map<String, Object> key = jdbcTemplate.queryForMap(
                "SELECT perm_eid, bank_number FROM pib_customer_profile WHERE id = ?", other);
        Map<String, Object> conflicting = new LinkedHashMap<>();
        conflicting.put("perm_eid", String.valueOf(key.get("perm_eid")));
        conflicting.put("bank_number", String.valueOf(key.get("bank_number")));
        JsonNode duplicate = json(put("/api/tables/pib_customer_profile/" + id)
                .header(ApiKeyFilter.API_KEY_HEADER, API_KEY)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(conflicting)), 409);
        assertEquals("DUPLICATE_KEY", duplicate.get("code").asText());
        assertEquals("uk_perm_bank", duplicate.get("uniqueKey").asText());
        assertError(put("/api/tables/pib_nickname_rule/" + firstId("pib_nickname_rule"))
                .header(ApiKeyFilter.API_KEY_HEADER, API_KEY)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"id\":999}"), 400, "id", "IMMUTABLE_FIELD");
        assertError(put("/api/tables/pib_nickname_rule/999999")
                .header(ApiKeyFilter.API_KEY_HEADER, API_KEY)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"rule_template\":\"x\"}"), 404, null, null);
        assertError(delete("/api/tables/pib_account/999999")
                .header(ApiKeyFilter.API_KEY_HEADER, API_KEY), 404, null, null);
        assertEquals("NOT_FOUND", json(delete("/api/tables/pib_account/999999")
                .header(ApiKeyFilter.API_KEY_HEADER, API_KEY), 404).get("code").asText());
    }

    @Test
    void writeGateRequiresKeyWhileGetsStayOpen() throws Exception {
        long id = firstId("pib_business_journal");
        mockMvc.perform(put("/api/tables/pib_business_journal/" + id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"error_code\":\"X\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
        mockMvc.perform(delete("/api/tables/pib_business_journal/" + id))
                .andExpect(status().isUnauthorized());
        org.springframework.mock.web.MockHttpServletResponse response =
                new org.springframework.mock.web.MockHttpServletResponse();
        new ApiKeyFilter("").doFilter(
                new org.springframework.mock.web.MockHttpServletRequest("PUT", "/api/tables/pib_account/1"),
                response, (req, res) -> { });
        assertEquals(503, response.getStatus());
        assertTrue(response.getContentAsString().contains("WRITE_API_DISABLED"));
        mockMvc.perform(get("/api/tables/pib_account"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("OK"));
    }

    private void assertError(org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder builder,
                             int status, String field, String code) throws Exception {
        JsonNode error = json(builder, status);
        if (field != null) {
            assertEquals("INVALID_REQUEST", error.get("code").asText());
            boolean found = false;
            for (JsonNode item : error.get("fieldErrors")) {
                if (field.equals(item.get("field").asText()) && code.equals(item.get("code").asText())) {
                    found = true;
                }
            }
            assertTrue(found, "Expected " + field + "/" + code + " in " + error);
        } else {
            assertEquals("NOT_FOUND", error.get("code").asText());
        }
    }

    private JsonNode json(org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder builder,
                          int status) throws Exception {
        MvcResult result = mockMvc.perform(builder).andExpect(
                org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().is(status)).andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString());
    }

    private long insertIsolated(CreateTableSpec spec) {
        if (spec == CreateTableSpec.BUSINESS_JOURNAL) {
            jdbcTemplate.update("INSERT INTO pib_business_journal "
                    + "(request_id, perm_eid, channel, event_type, result_status) "
                    + "VALUES ('table-crud-isolated', '', 'HBAP', 'LOGON_SUCCESS', 'SUCCESS')");
            return jdbcTemplate.queryForObject(
                    "SELECT MAX(id) FROM pib_business_journal WHERE request_id = 'table-crud-isolated'",
                    Long.class);
        }
        // Use an existing row's key shape but a fresh unique value for every table.
        String suffix = String.valueOf(System.nanoTime() % 100000000L);
        switch (spec) {
            case CHANNEL_BANK_MAPPING -> jdbcTemplate.update("INSERT INTO pib_channel_bank_mapping "
                    + "(channel, bank_number, namespace_name, enabled) VALUES ('AMH', '0004', 'AMH', 'Y')");
            case CUSTOMER_PROFILE -> jdbcTemplate.update("INSERT INTO pib_customer_profile "
                    + "(perm_eid, bank_number, customer_status) VALUES (?, '0004', 'R')", "E" + suffix);
            case ACCOUNT -> jdbcTemplate.update("INSERT INTO pib_account "
                    + "(account_id, perm_eid, bank_number, product_type, account_status) "
                    + "VALUES (?, ?, '0004', 'DEPOSIT', 'ACTIVE')", "ISO" + suffix, "E100000001");
            case ACCOUNT_PACKAGE -> jdbcTemplate.update("INSERT INTO pib_account_package "
                    + "(package_code, perm_eid, package_type, package_status) "
                    + "VALUES (?, 'E100000001', 'B_MAIN', 'ACTIVE')", "ISO" + suffix);
            case NICKNAME_RULE -> jdbcTemplate.update("INSERT INTO pib_nickname_rule "
                    + "(group_key, channel, rule_template, priority) VALUES (?, 'HBAP', 'x', 77)",
                    "ISO" + suffix);
            default -> throw new IllegalStateException("Unexpected spec " + spec);
        }
        return jdbcTemplate.queryForObject("SELECT MAX(id) FROM " + spec.getTable(), Long.class);
    }

    private static String writableColumn(CreateTableSpec spec) {
        return switch (spec) {
            case CHANNEL_BANK_MAPPING -> "enabled";
            case CUSTOMER_PROFILE -> "post_reg_action_flag";
            case ACCOUNT -> "nickname";
            case ACCOUNT_PACKAGE -> "payload";
            case NICKNAME_RULE -> "rule_template";
            case BUSINESS_JOURNAL -> "error_code";
        };
    }

    private static Object patchValue(CreateTableSpec spec, String column, String current) {
        return switch (column) {
            case "enabled" -> "Y";
            case "payload" -> "{\"t\":\"crud\"}";
            default -> current.isEmpty() ? "crud-update" : current + "-u";
        };
    }

    private long firstId(String table) {
        return jdbcTemplate.queryForObject("SELECT MIN(id) FROM " + table, Long.class);
    }

    private int countById(CreateTableSpec spec, long id) {
        return jdbcTemplate.queryForObject("SELECT COUNT(*) FROM " + spec.getTable() + " WHERE id = ?",
                Integer.class, id);
    }

    private int count(String table) {
        return jdbcTemplate.queryForObject("SELECT COUNT(*) FROM " + table, Integer.class);
    }
}
