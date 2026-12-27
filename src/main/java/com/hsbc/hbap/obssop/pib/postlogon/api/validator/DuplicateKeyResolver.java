package com.hsbc.hbap.obssop.pib.postlogon.api.validator;

import com.hsbc.hbap.obssop.pib.postlogon.api.model.create.CreateTableSpec;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.dao.DataAccessException;

/** Resolves a stable unique-key name from MySQL 1062 / H2 23505 exceptions. */
public final class DuplicateKeyResolver {

    private static final Pattern MYSQL_KEY = Pattern.compile(
            "for key '(?:[^']*\\.)?([A-Za-z0-9_]+)'");
    private static final Pattern H2_INDEX = Pattern.compile(
            "Unique index or primary key violation: \"([A-Za-z0-9_]+)_INDEX_");

    private DuplicateKeyResolver() {
    }

    /**
     * Returns the canonical unique-key name, {@code PRIMARY}, or {@code UNKNOWN_UK}.
     * Exception messages are inspected internally only and never returned to callers.
     */
    public static String resolve(CreateTableSpec spec, Map<String, Object> values, DataAccessException ex) {
        String extracted = extractFromMessage(messageChain(ex));
        if (extracted != null) {
            if ("PRIMARY".equals(extracted)) {
                return "PRIMARY";
            }
            for (String key : spec.getUniqueKeys().keySet()) {
                if (key.equalsIgnoreCase(extracted)) {
                    return key;
                }
            }
        }
        String byColumns = spec.uniqueKeyForColumns(values.keySet());
        if (byColumns != null) {
            return byColumns;
        }
        if (values.containsKey("id")) {
            return "PRIMARY";
        }
        return "UNKNOWN_UK";
    }

    private static String messageChain(Throwable ex) {
        List<String> parts = new ArrayList<>();
        Throwable current = ex;
        while (current != null) {
            if (current.getMessage() != null) {
                parts.add(current.getMessage());
            }
            current = current.getCause();
        }
        return String.join(" | ", parts);
    }

    private static String extractFromMessage(String message) {
        if (message == null || message.isBlank()) {
            return null;
        }
        if (message.toUpperCase(Locale.ROOT).contains("PRIMARY KEY ON")) {
            return "PRIMARY";
        }
        Matcher mysql = MYSQL_KEY.matcher(message);
        if (mysql.find()) {
            return mysql.group(1);
        }
        Matcher h2 = H2_INDEX.matcher(message);
        if (h2.find()) {
            return h2.group(1).toLowerCase(Locale.ROOT);
        }
        return null;
    }
}
