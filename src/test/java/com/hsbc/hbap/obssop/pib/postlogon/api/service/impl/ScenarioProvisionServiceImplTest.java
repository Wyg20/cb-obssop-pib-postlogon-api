package com.hsbc.hbap.obssop.pib.postlogon.api.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.hsbc.hbap.obssop.pib.postlogon.api.exception.CreateApiException;
import com.hsbc.hbap.obssop.pib.postlogon.api.exception.ProvisionException;
import com.hsbc.hbap.obssop.pib.postlogon.api.model.scenario.ScenarioCard;
import com.hsbc.hbap.obssop.pib.postlogon.api.service.ScenarioPlanFactory;
import com.hsbc.hbap.obssop.pib.postlogon.api.service.ScenarioProvisionService;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

/** Plan factory value rules plus service-level transaction rollback. */
@SpringBootTest
@ActiveProfiles("test")
class ScenarioProvisionServiceImplTest {

    @Autowired
    private ScenarioPlanFactory planFactory;

    @Autowired
    private ScenarioProvisionService provisionService;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void channelNormalizationAndBankNumbersFollowAuthoritativeMapping() {
        assertEquals("HBAP", planFactory.normalizeChannel(null));
        assertEquals("HBAP", planFactory.normalizeChannel(""));
        assertEquals("HBAP", planFactory.normalizeChannel("AMH"));
        assertEquals("HASE", planFactory.normalizeChannel("hase"));
        assertEquals("0004", planFactory.bankNumberOf("HBAP"));
        assertEquals("0024", planFactory.bankNumberOf("HASE"));
        assertEquals("HBAP", planFactory.namespaceOf("AMH"));
        assertEquals("HASE", planFactory.namespaceOf("HASE"));
        CreateApiException ex = assertThrows(CreateApiException.class,
                () -> planFactory.normalizeChannel("UNKNOWN"));
        assertEquals("INVALID_REQUEST", ex.getCode());
        assertEquals("INVALID_ENUM", ex.getFieldErrors().get(0).code());
    }

    @Test
    void uniqueSuffixesAndPayloadsRespectColumnLimitsAndRequiredFields() {
        String first = planFactory.newUniqueSuffix();
        String second = planFactory.newUniqueSuffix();
        assertNotEquals(first, second);
        assertTrue(first.matches("^[0-9]{9}$"));
        String requestId = planFactory.newRequestId();
        assertTrue(requestId.length() <= 64);
        assertTrue(planFactory.permEidOf(first).matches("^E[0-9]{9}$"));
        List<Map<String, Object>> payloads = planFactory.payloads("HBAP", requestId, first);
        assertEquals(6, payloads.size());
        assertEquals("0004", payloads.get(0).get("bank_number"));
        assertEquals("HBAP", payloads.get(0).get("namespace_name"));
        assertEquals("R", payloads.get(1).get("customer_status"));
        assertEquals("ACTIVE", payloads.get(3).get("package_status"));
        assertEquals(requestId, payloads.get(5).get("request_id"));
        assertTrue(planFactory.accountPayloads("HASE", first).size() >= 5);
        assertEquals("0024", planFactory.accountPayloads("HASE", first).get(0).get("bank_number"));
    }

    @Test
    void failedProvisionRollsBackEveryInsert() {
        int profiles = count("pib_customer_profile");
        int accounts = count("pib_account");
        int journals = count("pib_business_journal");
        assertThrows(ProvisionException.class, () -> provisionService.provision("INVALID"));
        assertEquals(profiles, count("pib_customer_profile"));
        assertEquals(accounts, count("pib_account"));
        assertEquals(journals, count("pib_business_journal"));
    }

    @Test
    void provisionedRequestIdIsStoredInBusinessJournal() {
        ScenarioCard card = provisionService.provision("HBAP");
        Integer found = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM pib_business_journal WHERE request_id = ? AND perm_eid = ?",
                Integer.class, card.requestId(), card.permEid());
        assertEquals(1, found);
        assertEquals(6, card.steps().size());
    }

    private int count(String table) {
        return jdbcTemplate.queryForObject("SELECT COUNT(*) FROM " + table, Integer.class);
    }
}
