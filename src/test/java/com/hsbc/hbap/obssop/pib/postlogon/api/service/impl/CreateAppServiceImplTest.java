package com.hsbc.hbap.obssop.pib.postlogon.api.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import com.hsbc.hbap.obssop.pib.postlogon.api.exception.CreateApiException;
import com.hsbc.hbap.obssop.pib.postlogon.api.model.create.CreateResponse;
import com.hsbc.hbap.obssop.pib.postlogon.api.model.create.CreateTableSpec;
import com.hsbc.hbap.obssop.pib.postlogon.api.service.CreateAppService;
import com.hsbc.hbap.obssop.pib.service.domain.nickname.NicknameCacheService;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

/** Verifies transaction boundaries, key generation, 409 mapping and post-commit cache refresh. */
@SpringBootTest
@ActiveProfiles("test")
@TestPropertySource(properties = "pib.write.api-key=local-test-fake-key-9f3a")
class CreateAppServiceImplTest {

    @Autowired
    private CreateAppService createAppService;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private javax.sql.DataSource dataSource;

    @MockitoBean
    private NicknameCacheService nicknameCacheService;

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
    void generatedKeyHolderAndSameTransactionReadBackWork() {
        Map<String, Object> values = new LinkedHashMap<>(Map.of(
                "perm_eid", "E100000009", "bank_number", "0004", "customer_status", "R"));
        CreateResponse response = createAppService.create(CreateTableSpec.CUSTOMER_PROFILE, values);
        assertEquals("CREATED", response.code());
        assertEquals("pib_customer_profile", response.table());
        assertTrue(response.id() > 0);
        assertEquals("R", response.data().get("customer_status"));
        assertEquals("N", response.data().get("channel_indicator"));
        assertNotNullTimestamp(response.data().get("created_at"));
        assertEquals(1, jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM pib_customer_profile WHERE id = ?", Integer.class, response.id()));
        verify(nicknameCacheService, never()).refresh();
    }

    @Test
    void explicitIdIsUsedWithoutGeneratedKey() {
        Map<String, Object> values = new LinkedHashMap<>(Map.of(
                "id", 888801L, "package_code", "PKG_E9", "perm_eid", "E100000009",
                "package_type", "B_MAIN", "package_status", "ACTIVE"));
        CreateResponse response = createAppService.create(CreateTableSpec.ACCOUNT_PACKAGE, values);
        assertEquals(888801L, response.id());
        assertEquals("PKG_E9", response.data().get("package_code"));
        assertEquals(1, jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM pib_account_package WHERE id = 888801", Integer.class));
        verify(nicknameCacheService, never()).refresh();
    }

    @Test
    void nicknameRuleRefreshRunsOnlyAfterCommit() {
        doAnswer(invocation -> {
            // An independent connection sees the row only after the INSERT transaction committed.
            try (java.sql.Connection connection = dataSource.getConnection();
                 java.sql.Statement statement = connection.createStatement();
                 java.sql.ResultSet resultSet = statement.executeQuery(
                         "SELECT COUNT(*) FROM pib_nickname_rule WHERE group_key = 'E100000009_HBAP'")) {
                assertTrue(resultSet.next());
                assertEquals(1, resultSet.getInt(1),
                        "Cache refresh must run after transaction commit");
            }
            return null;
        }).when(nicknameCacheService).refresh();

        CreateResponse response = createAppService.create(CreateTableSpec.NICKNAME_RULE, Map.of(
                "group_key", "E100000009_HBAP", "channel", "HBAP",
                "rule_template", "deposit.default", "enabled", "Y", "priority", 10));
        assertEquals("CREATED", response.code());
        verify(nicknameCacheService, times(1)).refresh();
    }

    @Test
    void cacheRefreshFailureDoesNotAffectSuccessfulCreate() {
        doThrow(new IllegalStateException("local cache lock busy"))
                .when(nicknameCacheService).refresh();
        CreateResponse response = createAppService.create(CreateTableSpec.NICKNAME_RULE, Map.of(
                "group_key", "E100000009_HBAP", "channel", "HBAP", "rule_template", "deposit.default"));
        assertEquals("CREATED", response.code());
        assertTrue(response.id() > 0);
        verify(nicknameCacheService, times(1)).refresh();
    }

    @Test
    void duplicateKeyExceptionBecomes409AndDoesNotMutateDb() {
        Map<String, Object> first = new LinkedHashMap<>(Map.of(
                "perm_eid", "E100000009", "bank_number", "0004", "customer_status", "R"));
        createAppService.create(CreateTableSpec.CUSTOMER_PROFILE, first);
        int before = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM pib_customer_profile", Integer.class);
        CreateApiException ex = assertThrows(CreateApiException.class,
                () -> createAppService.create(CreateTableSpec.CUSTOMER_PROFILE, first));
        assertEquals(409, ex.getStatus().value());
        assertEquals("DUPLICATE_KEY", ex.getCode());
        assertEquals("uk_perm_bank", ex.getUniqueKey());
        assertEquals(before, jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM pib_customer_profile", Integer.class));

        Map<String, Object> explicitId = new LinkedHashMap<>(first);
        explicitId.put("id", 888802L);
        explicitId.put("perm_eid", "E100000008");
        createAppService.create(CreateTableSpec.CUSTOMER_PROFILE, explicitId);
        Map<String, Object> duplicateId = new LinkedHashMap<>(explicitId);
        duplicateId.put("perm_eid", "E100000007");
        CreateApiException pkEx = assertThrows(CreateApiException.class,
                () -> createAppService.create(CreateTableSpec.CUSTOMER_PROFILE, duplicateId));
        assertEquals("PRIMARY", pkEx.getUniqueKey());
    }

    private void assertNotNullTimestamp(Object value) {
        assertTrue(value instanceof java.time.LocalDateTime || value instanceof java.sql.Timestamp,
                "Expected a timestamp value, got " + value);
    }
}
