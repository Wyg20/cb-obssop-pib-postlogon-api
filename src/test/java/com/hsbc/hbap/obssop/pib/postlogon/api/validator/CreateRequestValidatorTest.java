package com.hsbc.hbap.obssop.pib.postlogon.api.validator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.hsbc.hbap.obssop.pib.postlogon.api.exception.CreateApiException;
import com.hsbc.hbap.obssop.pib.postlogon.api.model.create.ColumnSpec;
import com.hsbc.hbap.obssop.pib.postlogon.api.model.create.CreateTableSpec;
import com.hsbc.hbap.obssop.pib.postlogon.api.model.create.FieldError;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DuplicateKeyException;

/** Unit tests for the declarative 71-column spec, validator and duplicate-key resolver. */
class CreateRequestValidatorTest {

    private final CreateRequestValidator validator = new CreateRequestValidator();

    @Test
    void allSixTableSpecsMatchDdlColumnsAndRequiredLists() {
        assertEquals(6, CreateTableSpec.values().length);
        Map<CreateTableSpec, List<String>> expectedColumns = Map.of(
                CreateTableSpec.CHANNEL_BANK_MAPPING, List.of(
                        "id", "channel", "bank_number", "namespace_name", "enabled", "created_at"),
                CreateTableSpec.CUSTOMER_PROFILE, List.of(
                        "id", "perm_eid", "bank_number", "channel_indicator", "customer_status",
                        "registration_flag", "registration_handler", "suspend_start_date", "suspend_end_date",
                        "internal_customer_number", "specific_customer_indicator", "country_or_region_code",
                        "segment_codes", "wmc_indicator", "post_reg_action_flag", "related_flag",
                        "created_at", "updated_at"),
                CreateTableSpec.ACCOUNT, List.of(
                        "id", "account_id", "perm_eid", "bank_number", "product_type", "product_type_code",
                        "account_type", "account_sub_type", "account_portfolio_type", "profile_account_status",
                        "account_status", "channel_indicator", "specific_customer_indicator",
                        "collateral_indicator", "gw_indicator", "tmd_code", "activation_status", "currency",
                        "balance", "nickname", "related_flag", "package_code", "group_number",
                        "reference_ccy_code", "portfolio_id", "transaction_authority", "self_name_flag",
                        "equity_flag", "transfer_fee_flag", "information_time_format_code",
                        "fi_product_description", "display_order", "created_at"),
                CreateTableSpec.ACCOUNT_PACKAGE, List.of(
                        "id", "package_code", "perm_eid", "package_type", "package_status", "group_number",
                        "reference_ccy_code", "payload", "created_at"),
                CreateTableSpec.NICKNAME_RULE, List.of(
                        "id", "group_key", "channel", "rule_template", "default_package_code", "enabled",
                        "priority", "created_at"),
                CreateTableSpec.BUSINESS_JOURNAL, List.of(
                        "id", "request_id", "perm_eid", "channel", "event_type", "result_status",
                        "error_code", "message_body", "duration_ms", "created_at"));

        int businessColumnCount = 0;
        int requiredCount = 0;
        for (Map.Entry<CreateTableSpec, List<String>> entry : expectedColumns.entrySet()) {
            CreateTableSpec spec = entry.getKey();
            List<String> names = spec.getColumns().stream().map(ColumnSpec::getName).toList();
            assertEquals(entry.getValue(), names, "DDL column order mismatch for " + spec);
            businessColumnCount += names.size() - 1
                    - (names.contains("updated_at") ? 1 : 0) - 1;
            requiredCount += (int) spec.getColumns().stream().filter(ColumnSpec::isRequired).count();
            assertEquals(spec, CreateTableSpec.fromPath(spec.getPath()));
        }
        assertEquals(71, businessColumnCount);
        assertEquals(22, requiredCount);
        assertEquals(List.of("channel", "bank_number", "namespace_name"), requiredOf(CreateTableSpec.CHANNEL_BANK_MAPPING));
        assertEquals(List.of("perm_eid", "bank_number", "customer_status"), requiredOf(CreateTableSpec.CUSTOMER_PROFILE));
        assertEquals(List.of("account_id", "perm_eid", "bank_number", "product_type", "account_status"),
                requiredOf(CreateTableSpec.ACCOUNT));
        assertEquals(List.of("package_code", "perm_eid", "package_type", "package_status"),
                requiredOf(CreateTableSpec.ACCOUNT_PACKAGE));
        assertEquals(List.of("group_key", "channel", "rule_template"), requiredOf(CreateTableSpec.NICKNAME_RULE));
        assertEquals(List.of("request_id", "channel", "event_type", "result_status"),
                requiredOf(CreateTableSpec.BUSINESS_JOURNAL));
    }

    @Test
    void insertSqlUsesOnlyWhitelistedColumnsInDeclarationOrder() {
        CreateTableSpec spec = CreateTableSpec.CUSTOMER_PROFILE;
        String sql = spec.insertSql(Set.of("customer_status", "perm_eid", "bank_number"));
        assertEquals("INSERT INTO pib_customer_profile "
                + "(perm_eid, bank_number, customer_status) VALUES (:perm_eid, :bank_number, :customer_status)", sql);
        assertTrue(spec.selectByIdSql().startsWith("SELECT id, perm_eid, bank_number"));
        assertTrue(spec.selectByIdSql().endsWith("FROM pib_customer_profile WHERE id = :id"));
        assertEquals("uk_perm_bank", spec.uniqueKeyForColumns(Set.of("perm_eid", "bank_number", "foo")));
        assertNull(spec.uniqueKeyForColumns(Set.of("perm_eid")));
    }

    @Test
    void missingAndBlankRequiredFieldsAreReportedPerField() {
        for (CreateTableSpec spec : CreateTableSpec.values()) {
            Map<String, Object> body = minimalRequired(spec);
            for (String required : requiredOf(spec)) {
                Map<String, Object> missing = new LinkedHashMap<>(body);
                missing.remove(required);
                assertErrorCode(spec, missing, required, "REQUIRED");
                Map<String, Object> blank = new LinkedHashMap<>(body);
                blank.put(required, required.equals("customer_status") ? "   " : "");
                assertErrorCode(spec, blank, required, "REQUIRED");
            }
        }
    }

    @Test
    void unknownFieldAndInvalidTypesAreAggregated() {
        CreateApiException ex = assertThrows(CreateApiException.class,
                () -> validator.validate(CreateTableSpec.ACCOUNT,
                        Map.of("account_id", "A1", "perm_eid", "E100000009", "bank_number", "0004",
                                "product_type", "DEPOSIT", "account_status", "ACTIVE",
                                "id", "abc", "unknown_col", 7, "balance", true, "display_order", "1")));
        Map<String, String> codes = codesOf(ex);
        assertEquals("UNKNOWN_FIELD", codes.get("unknown_col"));
        assertEquals("INVALID_TYPE", codes.get("id"));
        assertEquals("INVALID_TYPE", codes.get("balance"));
        assertEquals("INVALID_TYPE", codes.get("display_order"));
        assertEquals(4, codes.size());
    }

    @Test
    void nullForDefaultedNonNullColumnIsRejectedAndNullableColumnsAcceptNull() {
        Map<String, Object> nullEnabled = new LinkedHashMap<>(minimalRequired(CreateTableSpec.CHANNEL_BANK_MAPPING));
        nullEnabled.put("enabled", null);
        CreateApiException ex = assertThrows(CreateApiException.class,
                () -> validator.validate(CreateTableSpec.CHANNEL_BANK_MAPPING, nullEnabled));
        assertEquals("INVALID_TYPE", codesOf(ex).get("enabled"));

        Map<String, Object> profile = minimalRequired(CreateTableSpec.CUSTOMER_PROFILE);
        profile.put("suspend_start_date", null);
        profile.put("suspend_end_date", null);
        profile.put("registration_handler", null);
        CreateApiException profileEx = assertThrows(CreateApiException.class,
                () -> validator.validate(CreateTableSpec.CUSTOMER_PROFILE, profile));
        assertEquals("INVALID_TYPE", codesOf(profileEx).get("registration_handler"));
        assertFalse(codesOf(profileEx).containsKey("suspend_start_date"));

        Map<String, Object> account = minimalRequired(CreateTableSpec.ACCOUNT);
        account.put("profile_account_status", null);
        assertEquals(null, validator.validate(CreateTableSpec.ACCOUNT, account).get("profile_account_status"));
    }

    @Test
    void enumFormatLengthRangeAndScaleErrorsAreExact() {
        Map<String, Object> account = minimalRequired(CreateTableSpec.ACCOUNT);
        account.put("product_type", "PADDING");
        account.put("account_status", "UNKNOWN");
        account.put("currency", "hkd");
        account.put("balance", "-1");
        account.put("display_order", 2147483648L);
        account.put("account_id", "X".repeat(33));
        Map<String, String> codes = codesOf(assertThrows(CreateApiException.class,
                () -> validator.validate(CreateTableSpec.ACCOUNT, account)));
        assertEquals("INVALID_ENUM", codes.get("product_type"));
        assertEquals("INVALID_ENUM", codes.get("account_status"));
        assertEquals("INVALID_FORMAT", codes.get("currency"));
        assertEquals("INVALID_RANGE", codes.get("balance"));
        assertEquals("INVALID_RANGE", codes.get("display_order"));
        assertEquals("INVALID_LENGTH", codes.get("account_id"));

        Map<String, Object> tooManyDecimals = minimalRequired(CreateTableSpec.ACCOUNT);
        tooManyDecimals.put("balance", "1.234");
        assertEquals("INVALID_SCALE", codesOf(assertThrows(CreateApiException.class,
                () -> validator.validate(CreateTableSpec.ACCOUNT, tooManyDecimals))).get("balance"));

        Map<String, Object> tooLarge = minimalRequired(CreateTableSpec.ACCOUNT);
        tooLarge.put("balance", "1000000000000000000.00");
        assertEquals("INVALID_RANGE", codesOf(assertThrows(CreateApiException.class,
                () -> validator.validate(CreateTableSpec.ACCOUNT, tooLarge))).get("balance"));

        Map<String, Object> invalidId = minimalRequired(CreateTableSpec.NICKNAME_RULE);
        invalidId.put("id", 0L);
        assertEquals("INVALID_RANGE", codesOf(assertThrows(CreateApiException.class,
                () -> validator.validate(CreateTableSpec.NICKNAME_RULE, invalidId))).get("id"));

        Map<String, Object> shortPermEid = minimalRequired(CreateTableSpec.CUSTOMER_PROFILE);
        shortPermEid.put("perm_eid", "E123");
        assertEquals("INVALID_FORMAT", codesOf(assertThrows(CreateApiException.class,
                () -> validator.validate(CreateTableSpec.CUSTOMER_PROFILE, shortPermEid))).get("perm_eid"));
    }

    @Test
    void dateDatetimeAndSemanticNormalizationWork() {
        Map<String, Object> profile = minimalRequired(CreateTableSpec.CUSTOMER_PROFILE);
        profile.put("customer_status", "REGISTERED");
        profile.put("suspend_start_date", "0000-00-00");
        profile.put("suspend_end_date", "---- -- --".replace(" ", ""));
        profile.put("created_at", "2026-12-26 18:30:00");
        profile.put("updated_at", "2026-12-26T18:30:00");
        Map<String, Object> normalized = validator.validate(CreateTableSpec.CUSTOMER_PROFILE, profile);
        assertEquals("R", normalized.get("customer_status"));
        assertNull(normalized.get("suspend_start_date"));
        assertNull(normalized.get("suspend_end_date"));
        assertEquals(LocalDateTime.of(2026, 12, 26, 18, 30), normalized.get("created_at"));
        assertEquals(LocalDateTime.of(2026, 12, 26, 18, 30), normalized.get("updated_at"));

        profile.put("suspend_start_date", "2026-01-01");
        profile.put("suspend_end_date", "2025-12-31");
        assertEquals("INVALID_DATE_RANGE", codesOf(assertThrows(CreateApiException.class,
                () -> validator.validate(CreateTableSpec.CUSTOMER_PROFILE, profile)))
                .get("suspend_end_date"));

        profile.put("suspend_start_date", "2026-02-30");
        profile.put("suspend_end_date", null);
        assertEquals("INVALID_DATE", codesOf(assertThrows(CreateApiException.class,
                () -> validator.validate(CreateTableSpec.CUSTOMER_PROFILE, profile)))
                .get("suspend_start_date"));

        profile.put("suspend_start_date", null);
        profile.put("created_at", "2026-12-26T18:30:00Z");
        assertEquals("INVALID_DATETIME", codesOf(assertThrows(CreateApiException.class,
                () -> validator.validate(CreateTableSpec.CUSTOMER_PROFILE, profile)))
                .get("created_at"));

        Map<String, Object> mapping = minimalRequired(CreateTableSpec.CHANNEL_BANK_MAPPING);
        mapping.put("enabled", "y");
        assertEquals("Y", validator.validate(CreateTableSpec.CHANNEL_BANK_MAPPING, mapping).get("enabled"));

        Map<String, Object> account = minimalRequired(CreateTableSpec.ACCOUNT);
        account.put("balance", "1234.5");
        assertEquals(new BigDecimal("1234.50"), validator.validate(CreateTableSpec.ACCOUNT, account).get("balance"));
        account.put("balance", 1234.5);
        assertEquals(new BigDecimal("1234.50"), validator.validate(CreateTableSpec.ACCOUNT, account).get("balance"));
    }

    @Test
    void emptyBodyIsRejectedWithBodyFieldError() {
        CreateApiException empty = assertThrows(CreateApiException.class,
                () -> validator.validate(CreateTableSpec.ACCOUNT, Map.of()));
        assertEquals("REQUIRED", codesOf(empty).get("body"));
        CreateApiException nullBody = assertThrows(CreateApiException.class,
                () -> validator.validate(CreateTableSpec.ACCOUNT, null));
        assertEquals("REQUIRED", codesOf(nullBody).get("body"));
    }

    @Test
    void duplicateKeyResolverHandlesMysqlAndH2Messages() {
        CreateTableSpec profile = CreateTableSpec.CUSTOMER_PROFILE;
        Map<String, Object> values = new LinkedHashMap<>(minimalRequired(profile));
        assertEquals("uk_perm_bank", DuplicateKeyResolver.resolve(profile, values,
                new DuplicateKeyException("Could not execute statement; SQL [n/a]; constraint [uk_perm_bank]; "
                        + "nested exception is java.sql.SQLIntegrityConstraintViolationException: "
                        + "Duplicate entry 'E100000009-0004' for key 'pib_postlogon.uk_perm_bank'")));
        assertEquals("uk_perm_bank", DuplicateKeyResolver.resolve(profile, values,
                new DuplicateKeyException("Unique index or primary key violation: "
                        + "\"UK_PERM_BANK_INDEX_9 ON PUBLIC.PIB_CUSTOMER_PROFILE(PERM_EID, BANK_NUMBER)\"")));
        assertEquals("PRIMARY", DuplicateKeyResolver.resolve(profile, values,
                new DuplicateKeyException("Unique index or primary key violation: "
                        + "\"PRIMARY KEY ON PUBLIC.PIB_CUSTOMER_PROFILE(ID)\"")));
        assertEquals("PRIMARY", DuplicateKeyResolver.resolve(profile, values,
                new DuplicateKeyException("Duplicate entry '21' for key 'PRIMARY'")));
        assertEquals("uk_perm_bank", DuplicateKeyResolver.resolve(profile, values,
                new DuplicateKeyException("unrecognised duplicate message")));
        assertEquals("PRIMARY", DuplicateKeyResolver.resolve(profile,
                Map.of("id", 21L), new DuplicateKeyException("unrecognised duplicate message")));
        assertEquals("UNKNOWN_UK", DuplicateKeyResolver.resolve(CreateTableSpec.BUSINESS_JOURNAL,
                Map.of("request_id", "r"), new DuplicateKeyException("unrecognised duplicate message")));
        assertEquals("uk_group_channel_priority", DuplicateKeyResolver.resolve(CreateTableSpec.NICKNAME_RULE,
                Map.of("group_key", "G", "channel", "HBAP"),
                new DuplicateKeyException("Unique index or primary key violation: "
                        + "\"UK_GROUP_CHANNEL_PRIORITY_INDEX_3 ON PUBLIC.PIB_NICKNAME_RULE\"")));
    }

    private List<String> requiredOf(CreateTableSpec spec) {
        return spec.getColumns().stream().filter(ColumnSpec::isRequired)
                .map(ColumnSpec::getName).toList();
    }

    private void assertErrorCode(CreateTableSpec spec, Map<String, Object> body,
                                 String field, String code) {
        CreateApiException ex = assertThrows(CreateApiException.class, () -> validator.validate(spec, body),
                () -> "Expected " + code + " on " + spec + "." + field);
        assertEquals(code, codesOf(ex).get(field), () -> "Errors were " + codesOf(ex));
    }

    private Map<String, String> codesOf(CreateApiException ex) {
        return ex.getFieldErrors().stream()
                .collect(Collectors.toMap(FieldError::field, FieldError::code, (a, b) -> a));
    }

    private Map<String, Object> minimalRequired(CreateTableSpec spec) {
        Map<String, Object> body = new LinkedHashMap<>();
        switch (spec) {
            case CHANNEL_BANK_MAPPING -> body.putAll(Map.of(
                    "channel", "HBAP", "bank_number", "0004", "namespace_name", "HBAP"));
            case CUSTOMER_PROFILE -> body.putAll(Map.of(
                    "perm_eid", "E100000009", "bank_number", "0004", "customer_status", "R"));
            case ACCOUNT -> body.putAll(Map.of(
                    "account_id", "E9DEP001", "perm_eid", "E100000009", "bank_number", "0004",
                    "product_type", "DEPOSIT", "account_status", "ACTIVE"));
            case ACCOUNT_PACKAGE -> body.putAll(Map.of(
                    "package_code", "PKG_E9", "perm_eid", "E100000009",
                    "package_type", "B_MAIN", "package_status", "ACTIVE"));
            case NICKNAME_RULE -> body.putAll(Map.of(
                    "group_key", "E100000009_HBAP", "channel", "HBAP", "rule_template", "deposit.default"));
            case BUSINESS_JOURNAL -> body.putAll(Map.of(
                    "request_id", "r-0001", "channel", "HBAP",
                    "event_type", "LOGON_SUCCESS", "result_status", "SUCCESS"));
            default -> throw new IllegalStateException("Unhandled spec " + spec);
        }
        return body;
    }
}
