package com.hsbc.hbap.obssop.pib.postlogon.api.infrastructure.dao;

import com.hsbc.hbap.obssop.pib.postlogon.api.model.create.CreateTableSpec;
import com.hsbc.hbap.obssop.pib.postlogon.api.model.table.TableQuery;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * Metadata-driven, fully parameterized list / detail / update / delete / existence DAO.
 * SQL identifiers are produced exclusively from {@link CreateTableSpec}; every value is
 * bound as a named parameter, so no request string ever reaches the SQL text.
 */
@Repository
public class TableQueryDao {

    private final NamedParameterJdbcTemplate jdbc;

    public TableQueryDao(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public List<Map<String, Object>> list(TableQuery q) {
        CreateTableSpec spec = q.spec();
        String sql = spec.selectPageSql(q.sortColumn(), q.sortDirection(), q.filters());
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("limit", q.size())
                .addValue("offset", (long) (q.page() - 1) * q.size());
        addFilters(params, q.filters());
        return jdbc.query(sql, params, new CreateRowMapper());
    }

    public long count(TableQuery q) {
        String sql = q.spec().countSql() + q.spec().filterSql(q.filters());
        MapSqlParameterSource params = new MapSqlParameterSource();
        addFilters(params, q.filters());
        Long value = jdbc.queryForObject(sql, params, Long.class);
        return value == null ? 0L : value;
    }

    /** Returns the full row or null when the primary key does not exist. */
    public Map<String, Object> findById(CreateTableSpec spec, long id) {
        List<Map<String, Object>> rows = jdbc.query(spec.selectByIdSql(),
                new MapSqlParameterSource("id", id), new CreateRowMapper());
        return rows.isEmpty() ? null : rows.get(0);
    }

    public int update(CreateTableSpec spec, long id, Map<String, Object> values) {
        MapSqlParameterSource params = new MapSqlParameterSource();
        values.forEach(params::addValue);
        params.addValue("id", id);
        return jdbc.update(spec.updateSql(values.keySet()), params);
    }

    public int delete(CreateTableSpec spec, long id) {
        return jdbc.update(spec.deleteByIdSql(), new MapSqlParameterSource("id", id));
    }

    /**
     * Existence probe used by the reference-integrity component. The table must resolve to
     * a spec enum constant and each condition column must be whitelisted by that spec.
     */
    public boolean exists(String table, Map<String, Object> conditions) {
        CreateTableSpec spec;
        try {
            spec = CreateTableSpec.fromTable(table);
        } catch (IllegalArgumentException ex) {
            return false;
        }
        if (conditions == null || conditions.isEmpty()) {
            return false;
        }
        StringBuilder sql = new StringBuilder("SELECT 1 FROM ").append(spec.getTable()).append(" WHERE ");
        MapSqlParameterSource params = new MapSqlParameterSource();
        int index = 0;
        for (Map.Entry<String, Object> entry : conditions.entrySet()) {
            if (spec.findColumn(entry.getKey()).isEmpty()) {
                return false;
            }
            if (index > 0) {
                sql.append(" AND ");
            }
            String param = "p" + index;
            sql.append(entry.getKey()).append(" = :").append(param);
            params.addValue(param, entry.getValue());
            index++;
        }
        sql.append(" LIMIT 1");
        List<Integer> rows = jdbc.query(sql.toString(), params, (rs, rowNum) -> rs.getInt(1));
        return !rows.isEmpty();
    }

    private static void addFilters(MapSqlParameterSource params, Map<String, Object> filters) {
        Map<String, Object> safe = filters == null ? new LinkedHashMap<>() : filters;
        safe.forEach((name, value) -> params.addValue("f_" + name, value));
    }
}
