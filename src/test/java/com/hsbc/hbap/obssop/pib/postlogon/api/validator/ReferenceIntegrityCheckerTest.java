package com.hsbc.hbap.obssop.pib.postlogon.api.validator;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.hsbc.hbap.obssop.pib.postlogon.api.exception.CreateApiException;
import com.hsbc.hbap.obssop.pib.postlogon.api.model.create.CreateTableSpec;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

/** Composite key, single column, SHOULD-only and reverse-reference rules. */
@SpringBootTest
@ActiveProfiles("test")
class ReferenceIntegrityCheckerTest {

    @Autowired
    private ReferenceIntegrityChecker checker;

    @Test
    void accountUsesCompositeKeyAndPackageUsesSingleColumn() {
        assertDoesNotThrow(() -> checker.validate(CreateTableSpec.ACCOUNT,
                values("perm_eid", "E100000001", "bank_number", "0004")));
        assertDoesNotThrow(() -> checker.validate(CreateTableSpec.ACCOUNT_PACKAGE,
                values("perm_eid", "E100000001", "bank_number", "9999")));
        assertReference("perm_eid", () -> checker.validate(CreateTableSpec.ACCOUNT,
                values("perm_eid", "E100000001", "bank_number", "0024")));
        assertReference("perm_eid", () -> checker.validate(CreateTableSpec.ACCOUNT,
                values("perm_eid", "E999999999", "bank_number", "0004")));
        assertReference("perm_eid", () -> checker.validate(CreateTableSpec.ACCOUNT_PACKAGE,
                values("perm_eid", "E999999999")));
    }

    @Test
    void journalOnlyValidatesNonBlankPermEid() {
        assertDoesNotThrow(() -> checker.validate(CreateTableSpec.BUSINESS_JOURNAL, Map.of()));
        assertDoesNotThrow(() -> checker.validate(CreateTableSpec.BUSINESS_JOURNAL,
                values("perm_eid", "")));
        assertDoesNotThrow(() -> checker.validate(CreateTableSpec.BUSINESS_JOURNAL,
                values("perm_eid", "E100000001")));
        assertReference("perm_eid", () -> checker.validate(CreateTableSpec.BUSINESS_JOURNAL,
                values("perm_eid", "E999999999")));
    }

    @Test
    void packageCodeGroupKeyAndBankNumberAreNeverHardChecked() {
        assertDoesNotThrow(() -> checker.validate(CreateTableSpec.ACCOUNT,
                values("perm_eid", "E100000001", "bank_number", "0004",
                        "package_code", "MISSING_E6")));
        assertDoesNotThrow(() -> checker.validate(CreateTableSpec.NICKNAME_RULE,
                values("group_key", "EMPTY_GROUP_HASE", "channel", "HASE")));
        assertDoesNotThrow(() -> checker.validate(CreateTableSpec.CUSTOMER_PROFILE,
                values("perm_eid", "E100000009", "bank_number", "0001")));
    }

    @Test
    void patchValidationCompletesMissingFieldsFromCurrentRow() {
        Map<String, Object> current = values("perm_eid", "E100000001", "bank_number", "0004");
        assertDoesNotThrow(() -> checker.validatePatch(CreateTableSpec.ACCOUNT,
                values("nickname", "New"), current));
        assertReference("perm_eid", () -> checker.validatePatch(CreateTableSpec.ACCOUNT,
                values("perm_eid", "E999999999"), current));
    }

    @Test
    void deleteOfReferencedProfileReturns409AndUnreferencedProfilePasses() {
        Map<String, Object> referenced = values("perm_eid", "E100000001", "bank_number", "0004");
        CreateApiException ex = assertThrows(CreateApiException.class,
                () -> checker.assertNotReferenced(CreateTableSpec.CUSTOMER_PROFILE, 1L, referenced));
        assertEquals(409, ex.getStatus().value());
        assertEquals("REFERENCE_CONSTRAINT", ex.getCode());
        assertDoesNotThrow(() -> checker.assertNotReferenced(CreateTableSpec.CUSTOMER_PROFILE, 999L,
                values("perm_eid", "E999999999", "bank_number", "0004")));
        assertDoesNotThrow(() -> checker.assertNotReferenced(CreateTableSpec.ACCOUNT, 1L, referenced));
    }

    private static void assertReference(String field, Runnable action) {
        CreateApiException ex = assertThrows(CreateApiException.class, action::run);
        assertEquals(400, ex.getStatus().value());
        assertEquals("INVALID_REQUEST", ex.getCode());
        assertEquals("REFERENCE_NOT_FOUND", ex.getFieldErrors().get(0).code());
        assertEquals(field, ex.getFieldErrors().get(0).field());
    }

    private static Map<String, Object> values(Object... pairs) {
        Map<String, Object> result = new LinkedHashMap<>();
        for (int i = 0; i < pairs.length; i += 2) {
            result.put(String.valueOf(pairs[i]), pairs[i + 1]);
        }
        return result;
    }
}
