package com.hsbc.hbap.obssop.pib.postlogon.api.validator;

import com.hsbc.hbap.obssop.pib.postlogon.api.exception.CreateApiException;
import com.hsbc.hbap.obssop.pib.postlogon.api.model.create.ColumnSpec;
import com.hsbc.hbap.obssop.pib.postlogon.api.model.create.CreateTableSpec;
import com.hsbc.hbap.obssop.pib.postlogon.api.model.create.FieldError;
import com.hsbc.hbap.obssop.pib.postlogon.api.model.table.TableQuery;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.stereotype.Component;

/**
 * Whitelists table names, sort columns/directions, filter columns and patch columns.
 * All values are normalized by {@link ColumnSpec#validateAndNormalize(Object)} before
 * they ever reach a SQL parameter binding.
 */
@Component
public class TableQueryValidator {

    private static final int DEFAULT_PAGE = 1;
    private static final int DEFAULT_SIZE = 20;
    private static final int MAX_SIZE = 100;

    /** Resolves a compile-time table enum; unknown/injected names become 400 INVALID_REQUEST. */
    public CreateTableSpec validateTable(String table) {
        try {
            return CreateTableSpec.fromTable(table);
        } catch (IllegalArgumentException ex) {
            throw CreateApiException.badRequest(List.of(new FieldError("table", "UNKNOWN_FIELD",
                    "Unknown table: " + (table == null ? "" : table))));
        }
    }

    /** Validates every list-query argument and returns an immutable, fully whitelisted query. */
    public TableQuery validateQuery(String table, String page, String size, String sort,
                                    List<String> filter) {
        CreateTableSpec spec = validateTable(table);
        List<FieldError> errors = new ArrayList<>();
        int pageNumber = positiveInt(page, DEFAULT_PAGE, "page", 1, Integer.MAX_VALUE, errors);
        int pageSize = positiveInt(size, DEFAULT_SIZE, "size", 1, MAX_SIZE, errors);
        String[] sortParts = whitelistSort(sort, spec, errors);
        Map<String, Object> filters = whitelistFilter(filter, spec, errors);
        if (!errors.isEmpty()) {
            throw CreateApiException.badRequest(errors);
        }
        return new TableQuery(spec, pageNumber, pageSize, sortParts[0], sortParts[1],
                Map.copyOf(filters));
    }

    /**
     * PUT patch semantics: only provided columns are validated, required columns are
     * exempt when absent, and the 13 auto columns are rejected with IMMUTABLE_FIELD.
     */
    public Map<String, Object> validatePatch(CreateTableSpec spec, Map<String, Object> body) {
        if (body == null || body.isEmpty()) {
            throw CreateApiException.badRequest(List.of(
                    new FieldError("body", "REQUIRED", "Request body must be a non-empty JSON object")));
        }
        List<FieldError> errors = new ArrayList<>();
        Map<String, Object> normalized = new LinkedHashMap<>();
        for (Map.Entry<String, Object> entry : body.entrySet()) {
            String name = entry.getKey();
            if (spec.findColumn(name).isEmpty()) {
                errors.add(new FieldError(name, "UNKNOWN_FIELD",
                        name + " is not a column of " + spec.getTable()));
            } else if (spec.isAutoColumn(name)) {
                errors.add(new FieldError(name, "IMMUTABLE_FIELD",
                        name + " is maintained by the database and cannot be updated"));
            }
        }
        if (!errors.isEmpty()) {
            throw CreateApiException.badRequest(errors);
        }
        for (Map.Entry<String, Object> entry : body.entrySet()) {
            ColumnSpec column = spec.findColumn(entry.getKey()).orElseThrow();
            normalized.put(entry.getKey(), column.validateAndNormalize(entry.getValue()));
        }
        return normalized;
    }

    private static int positiveInt(String raw, int fallback, String field, int min, int max,
                                   List<FieldError> errors) {
        if (raw == null || raw.isBlank()) {
            return fallback;
        }
        try {
            int value = Integer.parseInt(raw.trim());
            if (value < min || value > max) {
                errors.add(new FieldError(field, "INVALID_RANGE",
                        field + " must be between " + min + " and " + max));
                return fallback;
            }
            return value;
        } catch (NumberFormatException ex) {
            errors.add(new FieldError(field, "INVALID_TYPE", field + " must be an integer"));
            return fallback;
        }
    }

    private static String[] whitelistSort(String sort, CreateTableSpec spec, List<FieldError> errors) {
        String raw = sort == null || sort.isBlank() ? "id:ASC" : sort.trim();
        String[] parts = raw.split(":", -1);
        String column = parts.length > 0 ? parts[0] : "id";
        String direction = parts.length > 1 ? parts[1].toUpperCase(Locale.ROOT) : "ASC";
        if (parts.length != 2 || spec.findColumn(column).isEmpty()) {
            errors.add(new FieldError("sort", "UNKNOWN_FIELD",
                    "sort column is not a column of " + spec.getTable()));
            column = "id";
        }
        if (!"ASC".equals(direction) && !"DESC".equals(direction)) {
            errors.add(new FieldError("sort", "INVALID_ENUM",
                    "sort direction must be ASC or DESC"));
            direction = "ASC";
        }
        return new String[]{column, direction};
    }

    private static Map<String, Object> whitelistFilter(List<String> filter, CreateTableSpec spec,
                                                       List<FieldError> errors) {
        Map<String, Object> filters = new LinkedHashMap<>();
        if (filter == null) {
            return filters;
        }
        for (String raw : filter) {
            if (raw == null) {
                continue;
            }
            int separator = raw.indexOf('=');
            String column = separator < 0 ? raw : raw.substring(0, separator);
            String value = separator < 0 ? "" : raw.substring(separator + 1);
            if (spec.findColumn(column).isEmpty()) {
                errors.add(new FieldError("filter", "UNKNOWN_FIELD",
                        column + " is not a column of " + spec.getTable()));
                continue;
            }
            filters.put(column, spec.findColumn(column).orElseThrow().validateAndNormalize(value));
        }
        return filters;
    }
}
