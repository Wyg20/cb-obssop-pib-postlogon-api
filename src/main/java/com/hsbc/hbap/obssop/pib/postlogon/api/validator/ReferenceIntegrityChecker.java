package com.hsbc.hbap.obssop.pib.postlogon.api.validator;

import com.hsbc.hbap.obssop.pib.postlogon.api.exception.CreateApiException;
import com.hsbc.hbap.obssop.pib.postlogon.api.infrastructure.dao.TableQueryDao;
import com.hsbc.hbap.obssop.pib.postlogon.api.model.create.CreateTableSpec;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

/**
 * Single source of truth for cross-table reference rules, shared by the six create
 * endpoints, the PUT/DELETE table endpoints and the scenario orchestrator.
 *
 * <p>Hard rules: account uses the composite key (perm_eid, bank_number); account_package
 * and journal use perm_eid alone (journal only when non-blank). package_code / group_key /
 * bank_number remain SHOULD-level advisory checks and are deliberately not enforced so
 * the E6 package-degradation and E7 empty-group retry demonstrations keep working.
 */
@Component
public class ReferenceIntegrityChecker {

    private static final String PROFILE = "pib_customer_profile";
    private static final String ACCOUNT = "pib_account";
    private static final String ACCOUNT_PACKAGE = "pib_account_package";
    private static final String JOURNAL = "pib_business_journal";

    private final TableQueryDao dao;

    public ReferenceIntegrityChecker(TableQueryDao dao) {
        this.dao = dao;
    }

    /** Validates a create (or orchestrator step) payload before any INSERT. */
    public void validate(CreateTableSpec spec, Map<String, Object> values) {
        Map<String, Object> safe = values == null ? Map.of() : values;
        switch (spec) {
            case ACCOUNT -> requireProfile(compositeKey(safe), "perm_eid");
            case ACCOUNT_PACKAGE -> requireProfile(singleKey(safe), "perm_eid");
            case BUSINESS_JOURNAL -> {
                Object permEid = safe.get("perm_eid");
                if (permEid != null && !String.valueOf(permEid).isBlank()) {
                    requireProfile(singleKey(safe), "perm_eid");
                }
            }
            default -> {
                // CHANNEL_BANK_MAPPING / CUSTOMER_PROFILE / NICKNAME_RULE have no MUST parent.
            }
        }
    }

    /** PUT patch semantics: complete the row from its current state, then apply the same rules. */
    public void validatePatch(CreateTableSpec spec, Map<String, Object> patch,
                              Map<String, Object> current) {
        Map<String, Object> merged = new LinkedHashMap<>(current == null ? Map.of() : current);
        if (patch != null) {
            merged.putAll(patch);
        }
        validate(spec, merged);
    }

    /** DELETE reverse-reference check; only a customer profile can be a referenced parent. */
    public void assertNotReferenced(CreateTableSpec spec, long id, Map<String, Object> row) {
        if (spec != CreateTableSpec.CUSTOMER_PROFILE || row == null) {
            return;
        }
        for (ReferenceRule rule : referenceRules(spec)) {
            Map<String, Object> conditions = new LinkedHashMap<>();
            boolean skip = false;
            for (String column : rule.columns()) {
                Object value = row.get(column);
                if (value == null || String.valueOf(value).isBlank()) {
                    skip = true;
                    break;
                }
                conditions.put(column, value);
            }
            if (skip) {
                continue;
            }
            if (dao.exists(rule.childTable(), conditions)) {
                throw CreateApiException.referenceConstraint(rule.childTable());
            }
        }
    }

    private void requireProfile(Map<String, Object> conditions, String field) {
        if (conditions.isEmpty() || !dao.exists(PROFILE, conditions)) {
            throw CreateApiException.referenceNotFound(field, PROFILE, conditions.get("perm_eid"));
        }
    }

    private static Map<String, Object> compositeKey(Map<String, Object> values) {
        Map<String, Object> key = new LinkedHashMap<>();
        Object permEid = values.get("perm_eid");
        Object bankNumber = values.get("bank_number");
        if (permEid == null || String.valueOf(permEid).isBlank()
                || bankNumber == null || String.valueOf(bankNumber).isBlank()) {
            return key;
        }
        key.put("perm_eid", permEid);
        key.put("bank_number", bankNumber);
        return key;
    }

    private static Map<String, Object> singleKey(Map<String, Object> values) {
        Map<String, Object> key = new LinkedHashMap<>();
        Object permEid = values.get("perm_eid");
        if (permEid != null && !String.valueOf(permEid).isBlank()) {
            key.put("perm_eid", permEid);
        }
        return key;
    }

    /** Reverse-reference rules: package_code is intentionally not part of this list. */
    private static List<ReferenceRule> referenceRules(CreateTableSpec spec) {
        if (spec != CreateTableSpec.CUSTOMER_PROFILE) {
            return List.of();
        }
        return List.of(
                new ReferenceRule(ACCOUNT, List.of("perm_eid", "bank_number")),
                new ReferenceRule(ACCOUNT_PACKAGE, List.of("perm_eid")),
                new ReferenceRule(JOURNAL, List.of("perm_eid")));
    }

    private record ReferenceRule(String childTable, List<String> columns) {
    }
}
