package com.hsbc.hbap.obssop.pib.postlogon.api.validator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.hsbc.hbap.obssop.pib.postlogon.api.exception.CreateApiException;
import com.hsbc.hbap.obssop.pib.postlogon.api.model.create.CreateTableSpec;
import com.hsbc.hbap.obssop.pib.postlogon.api.model.create.FieldError;
import com.hsbc.hbap.obssop.pib.postlogon.api.model.table.TableQuery;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** Whitelist, patch-semantics and auto-column tests for the metadata-driven query layer. */
class TableQueryValidatorTest {

    private final TableQueryValidator validator = new TableQueryValidator();

    @Test
    void fromTableAndAutoColumnRulesAreConsistentAcrossAllSixTables() {
        int auto = 0;
        for (CreateTableSpec spec : CreateTableSpec.values()) {
            assertEquals(spec, CreateTableSpec.fromTable(spec.getTable()));
            assertTrue(spec.isAutoColumn("id"));
            assertTrue(spec.isAutoColumn("created_at"));
            auto += (int) spec.getColumns().stream().filter(c -> spec.isAutoColumn(c.getName())).count();
        }
        assertEquals(13, auto);
        assertThrows(IllegalArgumentException.class, () -> CreateTableSpec.fromTable("pib_account; DROP"));
    }

    @Test
    void validQueryIsFullyWhitelistedAndDefaultsAreApplied() {
        TableQuery q = validator.validateQuery("pib_customer_profile", null, null, null, null);
        assertEquals(1, q.page());
        assertEquals(20, q.size());
        assertEquals("id", q.sortColumn());
        assertEquals("ASC", q.sortDirection());
        TableQuery filtered = validator.validateQuery("pib_customer_profile", "2", "5",
                "perm_eid:DESC", List.of("customer_status=R", "bank_number=0004"));
        assertEquals(2, filtered.page());
        assertEquals(5, filtered.size());
        assertEquals("perm_eid", filtered.sortColumn());
        assertEquals("DESC", filtered.sortDirection());
        assertEquals("R", filtered.filters().get("customer_status"));
        assertEquals("0004", filtered.filters().get("bank_number"));
    }

    @Test
    void illegalPageSizeSortAndUnknownColumnsReturnFieldErrors() {
        assertField("page", "INVALID_TYPE",
                () -> validator.validateQuery("pib_account", "abc", null, null, null));
        assertField("page", "INVALID_RANGE",
                () -> validator.validateQuery("pib_account", "0", null, null, null));
        assertField("size", "INVALID_RANGE",
                () -> validator.validateQuery("pib_account", null, "101", null, null));
        assertField("sort", "INVALID_ENUM",
                () -> validator.validateQuery("pib_account", null, null, "id:asc, DROP", null));
        assertField("sort", "UNKNOWN_FIELD",
                () -> validator.validateQuery("pib_account", null, null, "id;--:ASC", null));
        assertField("filter", "UNKNOWN_FIELD",
                () -> validator.validateQuery("pib_account", null, null, null,
                        List.of("1=1; DROP TABLE pib_account")));
        assertField("table", "UNKNOWN_FIELD",
                () -> validator.validateQuery("pib_account; DROP TABLE pib_account", null, null, null, null));
    }

    @Test
    void patchSemanticsAllowProvidedColumnsOnlyAndRejectAutoColumns() {
        Map<String, Object> patch = validator.validatePatch(CreateTableSpec.ACCOUNT,
                Map.of("nickname", "New Nickname"));
        assertEquals(1, patch.size());
        assertEquals("New Nickname", patch.get("nickname"));
        assertField("id", "IMMUTABLE_FIELD", () -> validator.validatePatch(
                CreateTableSpec.ACCOUNT, Map.of("id", 1)));
        assertField("created_at", "IMMUTABLE_FIELD", () -> validator.validatePatch(
                CreateTableSpec.ACCOUNT, Map.of("created_at", "2026-12-27 10:00:00")));
        assertField("unknown_col", "UNKNOWN_FIELD", () -> validator.validatePatch(
                CreateTableSpec.ACCOUNT, Map.of("unknown_col", 1)));
        assertField("body", "REQUIRED", () -> validator.validatePatch(
                CreateTableSpec.ACCOUNT, Map.of()));
    }

    private static void assertField(String field, String code, Runnable action) {
        CreateApiException ex = assertThrows(CreateApiException.class, action::run);
        assertEquals(400, ex.getStatus().value());
        assertEquals("INVALID_REQUEST", ex.getCode());
        assertTrue(ex.getFieldErrors().stream()
                        .anyMatch(e -> field.equals(e.field()) && code.equals(e.code())),
                "Expected " + field + "/" + code + " but got " + ex.getFieldErrors());
    }
}
