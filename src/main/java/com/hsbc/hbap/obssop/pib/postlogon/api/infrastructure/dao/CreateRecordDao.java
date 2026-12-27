package com.hsbc.hbap.obssop.pib.postlogon.api.infrastructure.dao;

import com.hsbc.hbap.obssop.pib.postlogon.api.model.create.CreateTableSpec;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

/**
 * Parameterized INSERT and same-transaction read-back for the six create tables.
 * Only whitelisted column names from {@link CreateTableSpec} can appear in generated SQL.
 */
@Repository
public class CreateRecordDao {

    /** Compile-time identifier only; values are bound as named parameters. */
    private static final String FIND_MAPPING_SQL = "SELECT id, channel, bank_number, namespace_name, enabled, "
            + "created_at FROM pib_channel_bank_mapping "
            + "WHERE channel = :channel AND namespace_name = :namespace_name LIMIT 1";
    private static final String CORRECT_MAPPING_SQL = "UPDATE pib_channel_bank_mapping "
            + "SET bank_number = :bank_number, enabled = :enabled WHERE id = :id";

    private final NamedParameterJdbcTemplate jdbc;

    public CreateRecordDao(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** Inserts one validated row and returns its explicit or generated primary key. */
    public long insert(CreateTableSpec spec, Map<String, Object> values) {
        MapSqlParameterSource params = new MapSqlParameterSource();
        values.forEach(params::addValue);
        String sql = spec.insertSql(values.keySet());
        if (values.containsKey("id")) {
            jdbc.update(sql, params);
            return ((Number) values.get("id")).longValue();
        }
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbc.update(sql, params, keyHolder, new String[]{"id"});
        Number key = keyHolder.getKey();
        if (key == null) {
            throw new IllegalStateException("Generated id unavailable for " + spec.getTable());
        }
        return key.longValue();
    }

    /** Reads the full row back by primary key so DB defaults and timestamps are visible. */
    public Map<String, Object> findById(CreateTableSpec spec, long id) {
        List<Map<String, Object>> rows = jdbc.query(spec.selectByIdSql(),
                new MapSqlParameterSource("id", id), new CreateRowMapper());
        if (rows.isEmpty()) {
            throw new IllegalStateException("Inserted row not found: " + spec.getTable() + " id=" + id);
        }
        return rows.get(0);
    }

    /**
     * Looks up the mapping row by its unique key {@code uk_channel_namespace}; used by the
     * scenario orchestrator's idempotent first step. Returns {@code null} when absent.
     */
    public Map<String, Object> findByChannelNamespace(String channel, String namespaceName) {
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("channel", channel)
                .addValue("namespace_name", namespaceName);
        List<Map<String, Object>> rows = jdbc.query(FIND_MAPPING_SQL, params, new CreateRowMapper());
        return rows.isEmpty() ? null : rows.get(0);
    }

    /** Aligns an existing mapping row with the authoritative bank number without touching its key. */
    public int correctMapping(long id, String bankNumber, String enabled) {
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("bank_number", bankNumber)
                .addValue("enabled", enabled)
                .addValue("id", id);
        return jdbc.update(CORRECT_MAPPING_SQL, params);
    }
}
