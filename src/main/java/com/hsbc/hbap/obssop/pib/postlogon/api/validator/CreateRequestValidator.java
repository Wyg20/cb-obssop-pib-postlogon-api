package com.hsbc.hbap.obssop.pib.postlogon.api.validator;

import com.hsbc.hbap.obssop.pib.postlogon.api.exception.CreateApiException;
import com.hsbc.hbap.obssop.pib.postlogon.api.model.create.ColumnSpec;
import com.hsbc.hbap.obssop.pib.postlogon.api.model.create.CreateTableSpec;
import com.hsbc.hbap.obssop.pib.postlogon.api.model.create.FieldError;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Component;

/**
 * Aggregates all field-level validation errors for a create request and returns a
 * normalized map containing only whitelisted column names.
 */
@Component
public class CreateRequestValidator {

    /**
     * Validates the request body against the table specification without short-circuiting.
     *
     * @param spec compile-time table specification
     * @param body raw snake_case JSON object
     * @return normalized column-to-value map in DDL column order
     * @throws CreateApiException 400 with every detected {@link FieldError}
     */
    public Map<String, Object> validate(CreateTableSpec spec, Map<String, Object> body) {
        if (body == null || body.isEmpty()) {
            throw CreateApiException.badRequest(List.of(
                    new FieldError("body", "REQUIRED", "Request body must be a non-empty JSON object")));
        }
        List<FieldError> errors = new ArrayList<>();
        checkUnknownFields(spec, body.keySet(), errors);
        Set<String> missingRequired = new HashSet<>();
        checkRequired(spec, body, errors, missingRequired);

        Map<String, Object> normalized = new LinkedHashMap<>();
        for (ColumnSpec column : spec.getColumns()) {
            String name = column.getName();
            if (!body.containsKey(name) || missingRequired.contains(name)) {
                continue;
            }
            try {
                normalized.put(name, column.validateAndNormalize(body.get(name)));
            } catch (CreateApiException ex) {
                errors.addAll(ex.getFieldErrors());
            }
        }
        checkSuspendDateRange(spec, normalized, errors);
        if (!errors.isEmpty()) {
            throw CreateApiException.badRequest(errors);
        }
        return normalized;
    }

    private void checkUnknownFields(CreateTableSpec spec, Set<String> keys, List<FieldError> errors) {
        for (String key : keys) {
            if (spec.findColumn(key).isEmpty()) {
                errors.add(new FieldError(key, "UNKNOWN_FIELD",
                        key + " is not a column of " + spec.getTable()));
            }
        }
    }

    private void checkRequired(CreateTableSpec spec, Map<String, Object> body,
                               List<FieldError> errors, Set<String> missingRequired) {
        for (ColumnSpec column : spec.getColumns()) {
            if (!column.isRequired()) {
                continue;
            }
            String name = column.getName();
            Object raw = body.get(name);
            if (!body.containsKey(name) || raw == null || (raw instanceof String text && text.isBlank())) {
                missingRequired.add(name);
                errors.add(new FieldError(name, "REQUIRED", name + " is required"));
            }
        }
    }

    private void checkSuspendDateRange(CreateTableSpec spec, Map<String, Object> normalized,
                                       List<FieldError> errors) {
        if (spec != CreateTableSpec.CUSTOMER_PROFILE) {
            return;
        }
        Object startValue = normalized.get("suspend_start_date");
        Object endValue = normalized.get("suspend_end_date");
        if (startValue instanceof LocalDate start && endValue instanceof LocalDate end && end.isBefore(start)) {
            errors.add(new FieldError("suspend_end_date", "INVALID_DATE_RANGE",
                    "suspend_end_date must be on or after suspend_start_date"));
        }
    }
}
