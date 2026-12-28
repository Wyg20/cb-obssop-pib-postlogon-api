package com.hsbc.hbap.obssop.pib.postlogon.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hsbc.hbap.obssop.pib.postlogon.api.config.ApiKeyFilter;
import com.hsbc.hbap.obssop.pib.postlogon.api.model.create.ColumnSpec;
import com.hsbc.hbap.obssop.pib.postlogon.api.model.create.CreateTableSpec;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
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
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * QA-owned independent regression for P0-2: 6 tables x 4 endpoints with patch semantics,
 * the 13 auto columns, unique-key conflicts, reverse references and SQL-injection boundary
 * cases (including matrix-variable bypass). DB row counts are asserted before/after every
 * rejected request so whitelist failures cannot silently damage data.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestPropertySource(properties = "pib.write.api-key=qa-crud-key-4d19")
class P0IncrementCrudQaTest {

    private static final String API_KEY = "qa-crud-key-4d19";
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

    /** The test seed has no journal rows; keep one row so all six tables are exercisable. */
    @BeforeEach
    void ensureJournalSeedRow() {
        Integer existing = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM pib_business_journal", Integer.class);
        if (existing == null || existing == 0) {
            jdbcTemplate.update("INSERT INTO pib_business_journal "
                    + "(request_id, perm_eid, channel, event_type, result_status) "
                    + "VALUES ('qa-crud-seed', '', 'HBAP', 'LOGON_SUCCESS', 'SUCCESS')");
        }
    }

    @Test
    void fourEndpointsOnAllSixTablesUseIsomorphicBodiesAndRealData() throws Exception {
        for (CreateTableSpec spec : CreateTableSpec.values()) {
            String table = spec.getTable();
            JsonNode list = json(get("/api/tables/" + table + "?page=1&size=2&sort=id:ASC"), 200);
            assertEquals("OK", list.get("code").asText());
            assertEquals(table, list.get("table").asText());
            assertEquals(1, list.get("page").asInt());
            assertEquals(2, list.get("size").asInt());
            assertTrue(list.get("total").asLong() > 0);
            assertTrue(list.get("items").size() <= 2);
            long id = list.get("items").get(0).get("id").asLong();
            if (list.get("items").size() > 1) {
                assertTrue(id < list.get("items").get(1).get("id").asLong(),
                        "ASC ordering broken for " + table);
            }
            JsonNode desc = json(get("/api/tables/" + table + "?sort=id:DESC&size=2"), 200);
            assertTrue(desc.get("items").get(0).get("id").asLong() >= id);

            JsonNode detail = json(get("/api/tables/" + table + "/" + id), 200);
            assertEquals("OK", detail.get("code").asText());
            assertEquals(table, detail.get("table").asText());
            assertEquals(id, detail.get("id").asLong());
            assertEquals(spec.getColumns().size(), detail.get("data").size());
            assertEquals(id, detail.get("data").get("id").asLong());

            String column = writableColumn(spec);
            String witness = witnessColumn(spec);
            String newValue = patchValue(spec);
            JsonNode before = detail.get("data");
            JsonNode updated = json(put("/api/tables/" + table + "/" + id)
                    .header(ApiKeyFilter.API_KEY_HEADER, API_KEY)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(Map.of(column, newValue))), 200);
            assertEquals("UPDATED", updated.get("code").asText());
            assertEquals(id, updated.get("id").asLong());
            assertEquals(table, updated.get("table").asText());
            assertEquals(spec.getColumns().size(), updated.get("data").size());
            assertEquals(newValue, updated.get("data").get(column).asText());
            assertEquals(before.get(witness).asText(), updated.get("data").get(witness).asText(),
                    "patch must not change unrelated columns of " + table);
            Object persisted = jdbcTemplate.queryForObject(
                    "SELECT " + column + " FROM " + table + " WHERE id = ?", String.class, id);
            assertEquals(newValue, String.valueOf(persisted));

            long isolatedId = insertIsolated(spec);
            JsonNode deleted = json(delete("/api/tables/" + table + "/" + isolatedId)
                    .header(ApiKeyFilter.API_KEY_HEADER, API_KEY), 200);
            assertEquals("DELETED", deleted.get("code").asText());
            assertEquals(0, countById(table, isolatedId));
        }
    }

    @Test
    void allThirteenAutoColumnsRejectPutWithImmutableField() throws Exception {
        List<String> instances = new ArrayList<>();
        int rejected = 0;
        for (CreateTableSpec spec : CreateTableSpec.values()) {
            for (ColumnSpec column : spec.getColumns()) {
                if (!spec.isAutoColumn(column.getName())) {
                    continue;
                }
                instances.add(spec.getTable() + "." + column.getName());
                long id = jdbcTemplate.queryForObject(
                        "SELECT MIN(id) FROM " + spec.getTable(), Long.class);
                JsonNode error = json(put("/api/tables/" + spec.getTable() + "/" + id)
                        .header(ApiKeyFilter.API_KEY_HEADER, API_KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"" + column.getName() + "\":1}"), 400);
                assertEquals("INVALID_REQUEST", error.get("code").asText());
                assertEquals("IMMUTABLE_FIELD", error.get("fieldErrors").get(0).get("code").asText());
                assertEquals(column.getName(), error.get("fieldErrors").get(0).get("field").asText());
                rejected++;
            }
        }
        assertEquals(13, instances.size(), "expected 13 auto-column instances: " + instances);
        assertEquals(13, rejected);
    }

    @Test
    void putUnknownColumnDuplicateKeyAndDeleteReferenceConstraint() throws Exception {
        long id = jdbcTemplate.queryForObject("SELECT MIN(id) FROM pib_customer_profile", Long.class);
        JsonNode unknown = json(put("/api/tables/pib_customer_profile/" + id)
                .header(ApiKeyFilter.API_KEY_HEADER, API_KEY)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"not_a_column\":1}"), 400);
        assertEquals("UNKNOWN_FIELD", unknown.get("fieldErrors").get(0).get("code").asText());

        Map<String, Object> key = jdbcTemplate.queryForMap(
                "SELECT perm_eid, bank_number FROM pib_customer_profile "
                        + "WHERE id <> ? ORDER BY id LIMIT 1", id);
        String original = jdbcTemplate.queryForObject(
                "SELECT perm_eid FROM pib_customer_profile WHERE id = ?", String.class, id);
        JsonNode duplicate = json(put("/api/tables/pib_customer_profile/" + id)
                .header(ApiKeyFilter.API_KEY_HEADER, API_KEY)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(key)), 409);
        assertEquals("DUPLICATE_KEY", duplicate.get("code").asText());
        assertEquals("uk_perm_bank", duplicate.get("uniqueKey").asText());
        assertEquals(original, jdbcTemplate.queryForObject(
                "SELECT perm_eid FROM pib_customer_profile WHERE id = ?", String.class, id));

        long referenced = jdbcTemplate.queryForObject(
                "SELECT p.id FROM pib_customer_profile p "
                        + "WHERE EXISTS (SELECT 1 FROM pib_account a WHERE a.perm_eid = p.perm_eid "
                        + "AND a.bank_number = p.bank_number) ORDER BY p.id LIMIT 1", Long.class);
        JsonNode constraint = json(delete("/api/tables/pib_customer_profile/" + referenced)
                .header(ApiKeyFilter.API_KEY_HEADER, API_KEY), 409);
        assertEquals("REFERENCE_CONSTRAINT", constraint.get("code").asText());
        assertEquals(1, countById("pib_customer_profile", referenced));
        assertEquals("NOT_FOUND", json(delete("/api/tables/pib_account/99999999")
                .header(ApiKeyFilter.API_KEY_HEADER, API_KEY), 404).get("code").asText());
        assertEquals("NOT_FOUND", json(get("/api/tables/pib_account/99999999"), 404)
                .get("code").asText());
    }

    @Test
    void injectionCasesAreRejectedByWhitelistsAndDatabaseStaysIntact() throws Exception {
        Map<String, Integer> before = counts();
        String[] maliciousTables = {
                "pib_account; DROP TABLE pib_account",
                "pib_account%3B%20DROP%20TABLE%20pib_account",
                "information_schema.tables",
                "pib_account UNION SELECT 1"
        };
        for (String table : maliciousTables) {
            JsonNode error = json(get("/api/tables/{table}", table), 400);
            assertEquals("INVALID_REQUEST", error.get("code").asText());
            assertEquals("UNKNOWN_FIELD", error.get("fieldErrors").get(0).get("code").asText());
        }
        String[] maliciousQueries = {
                "/api/tables/pib_account?sort=id;--:ASC",
                "/api/tables/pib_account?sort=id:asc%3Bdrop",
                "/api/tables/pib_account?sort=1=1:ASC",
                "/api/tables/pib_account?sort=id:SIDEWAYS",
                "/api/tables/pib_account?filter=1=1",
                "/api/tables/pib_account?filter=id=1 OR 1=1",
                "/api/tables/pib_account?filter=bank_number=0004' OR '1'='1",
                "/api/tables/pib_account?page=-1",
                "/api/tables/pib_account?page=1&size=0",
                "/api/tables/pib_account?page=1&size=101"
        };
        for (String query : maliciousQueries) {
            assertEquals(400, mockMvc.perform(get(query)).andReturn().getResponse().getStatus(),
                    "injection not blocked: " + query);
        }
        // Spring strips matrix variables before @PathVariable binding; assertCleanPath must reject.
        JsonNode matrix = json(get("/api/tables/pib_account;foo=bar/1"), 400);
        assertEquals("UNKNOWN_FIELD", matrix.get("fieldErrors").get(0).get("code").asText());
        assertEquals(before, counts(), "rejected requests must not mutate any table");
        assertTrue(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM pib_account WHERE account_status = 'ACTIVE'", Integer.class) > 0);
    }

    @Test
    void whitelistedFilterReturnsOnlyMatchingRowsAndPaginationIsStable() throws Exception {
        JsonNode filtered = json(get("/api/tables/pib_customer_profile"
                + "?page=1&size=100&sort=id:ASC&filter=customer_status=R"), 200);
        for (JsonNode row : filtered.get("items")) {
            assertEquals("R", row.get("customer_status").asText());
        }
        assertEquals(filtered.get("items").size(), filtered.get("total").asInt());
        Integer real = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM pib_customer_profile WHERE customer_status = 'R'", Integer.class);
        assertEquals(real.intValue(), filtered.get("total").asInt());
        JsonNode page2 = json(get("/api/tables/pib_customer_profile?page=2&size=1&sort=id:ASC"), 200);
        assertEquals(2, page2.get("page").asInt());
        assertEquals(1, page2.get("items").size());
    }

    private long insertIsolated(CreateTableSpec spec) {
        String suffix = String.valueOf(Math.floorMod(System.nanoTime(), 100000000L));
        switch (spec) {
            case CHANNEL_BANK_MAPPING -> jdbcTemplate.update("INSERT INTO pib_channel_bank_mapping "
                    + "(channel, bank_number, namespace_name, enabled) VALUES ('AMH', '0004', 'AMH', 'N')");
            case CUSTOMER_PROFILE -> jdbcTemplate.update("INSERT INTO pib_customer_profile "
                    + "(perm_eid, bank_number, customer_status) VALUES (?, '0004', 'R')",
                    "E" + String.format("%09d", Long.parseLong(suffix)));
            case ACCOUNT -> jdbcTemplate.update("INSERT INTO pib_account "
                    + "(account_id, perm_eid, bank_number, product_type, account_status) "
                    + "VALUES (?, 'E100000001', '0004', 'DEPOSIT', 'ACTIVE')", "QA" + suffix);
            case ACCOUNT_PACKAGE -> jdbcTemplate.update("INSERT INTO pib_account_package "
                    + "(package_code, perm_eid, package_type, package_status) "
                    + "VALUES (?, 'E100000001', 'B_MAIN', 'ACTIVE')", "QA" + suffix);
            case NICKNAME_RULE -> jdbcTemplate.update("INSERT INTO pib_nickname_rule "
                    + "(group_key, channel, rule_template, priority) VALUES (?, 'HBAP', 'qa', 91)",
                    "QA" + suffix);
            case BUSINESS_JOURNAL -> jdbcTemplate.update("INSERT INTO pib_business_journal "
                    + "(request_id, perm_eid, channel, event_type, result_status) "
                    + "VALUES (?, '', 'HBAP', 'LOGON_SUCCESS', 'SUCCESS')", "qa-isolated-" + suffix);
            default -> throw new IllegalStateException("Unexpected spec " + spec);
        }
        Long id = jdbcTemplate.queryForObject("SELECT MAX(id) FROM " + spec.getTable(), Long.class);
        assertNotNull(id);
        return id;
    }

    private static String patchValue(CreateTableSpec spec) {
        return spec == CreateTableSpec.CHANNEL_BANK_MAPPING ? "N" : "qa-" + System.nanoTime();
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

    private static String witnessColumn(CreateTableSpec spec) {
        return switch (spec) {
            case CHANNEL_BANK_MAPPING -> "channel";
            case CUSTOMER_PROFILE -> "customer_status";
            case ACCOUNT -> "account_status";
            case ACCOUNT_PACKAGE -> "package_status";
            case NICKNAME_RULE -> "channel";
            case BUSINESS_JOURNAL -> "event_type";
        };
    }

    private JsonNode json(MockHttpServletRequestBuilder builder, int expectedStatus) throws Exception {
        MvcResult result = mockMvc.perform(builder).andReturn();
        assertEquals(expectedStatus, result.getResponse().getStatus(),
                "unexpected status, body=" + result.getResponse().getContentAsString());
        return objectMapper.readTree(result.getResponse().getContentAsString());
    }

    private int countById(String table, long id) {
        Integer value = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM " + table + " WHERE id = ?", Integer.class, id);
        return value == null ? 0 : value;
    }

    private Map<String, Integer> counts() {
        Map<String, Integer> result = new LinkedHashMap<>();
        for (String table : TABLES) {
            result.put(table, jdbcTemplate.queryForObject("SELECT COUNT(*) FROM " + table, Integer.class));
        }
        return result;
    }
}
