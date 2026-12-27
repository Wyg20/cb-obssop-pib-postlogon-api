package com.hsbc.hbap.obssop.pib.postlogon.api.infrastructure.dao;

import java.sql.Date;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import org.springframework.jdbc.core.RowMapper;

/** Maps a database row to snake_case keys with ISO-friendly date/time values. */
public final class CreateRowMapper implements RowMapper<Map<String, Object>> {

    @Override
    public Map<String, Object> mapRow(ResultSet rs, int rowNum) throws SQLException {
        int count = rs.getMetaData().getColumnCount();
        Map<String, Object> row = new LinkedHashMap<>();
        for (int i = 1; i <= count; i++) {
            String label = rs.getMetaData().getColumnLabel(i).toLowerCase(Locale.ROOT);
            Object value = rs.getObject(i);
            if (value instanceof Timestamp timestamp) {
                value = timestamp.toLocalDateTime();
            } else if (value instanceof Date date) {
                value = date.toLocalDate();
            }
            row.put(label, value);
        }
        return row;
    }
}
