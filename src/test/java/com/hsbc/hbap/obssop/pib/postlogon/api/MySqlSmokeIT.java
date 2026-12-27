package com.hsbc.hbap.obssop.pib.postlogon.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

/**
 * Failsafe integration smoke against real MySQL (-Pmysql-smoke).
 * Verifies the 6 physical tables, 7 demo permEid scenarios and E7's 205 accounts.
 */
class MySqlSmokeIT {

    private static final String JDBC_URL = System.getenv("PIB_DB_URL") == null
            ? "jdbc:mysql://localhost:3306/pib_postlogon?useUnicode=true&characterEncoding=utf8"
                    + "&serverTimezone=UTC&allowPublicKeyRetrieval=true&useSSL=false"
            : System.getenv("PIB_DB_URL");
    private static final String USER = System.getenv("PIB_DB_USER") == null
            ? "root" : System.getenv("PIB_DB_USER");
    private static final String PASSWORD = System.getenv("PIB_DB_PASSWORD") == null
            ? "" : System.getenv("PIB_DB_PASSWORD");

    @Test
    void mysqlSchemaAndSeedDataArePresent() throws Exception {
        try (Connection connection = DriverManager.getConnection(JDBC_URL, USER, PASSWORD)) {
            Set<String> tables = Set.of("pib_channel_bank_mapping", "pib_customer_profile", "pib_account",
                    "pib_account_package", "pib_nickname_rule", "pib_business_journal");
            try (ResultSet rs = connection.getMetaData().getTables(null, "pib_postlogon", "%",
                    new String[]{"TABLE"})) {
                java.util.Set<String> found = new java.util.HashSet<>();
                while (rs.next()) {
                    found.add(rs.getString("TABLE_NAME"));
                }
                assertTrue(found.containsAll(tables), "Missing tables: " + tables);
            }
            try (PreparedStatement ps = connection.prepareStatement(
                    "SELECT COUNT(*) FROM pib_customer_profile"); ResultSet rs = ps.executeQuery()) {
                assertTrue(rs.next());
                assertEquals(6, rs.getInt(1));
            }
            try (PreparedStatement ps = connection.prepareStatement(
                    "SELECT COUNT(*) FROM pib_account WHERE perm_eid = 'E100000007'");
                 ResultSet rs = ps.executeQuery()) {
                assertTrue(rs.next());
                assertEquals(205, rs.getInt(1));
            }
        }
    }
}
