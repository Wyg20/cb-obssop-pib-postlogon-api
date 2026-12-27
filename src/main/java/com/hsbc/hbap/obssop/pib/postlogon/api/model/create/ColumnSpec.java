package com.hsbc.hbap.obssop.pib.postlogon.api.model.create;

import com.hsbc.hbap.obssop.pib.postlogon.api.exception.CreateApiException;
import com.hsbc.hbap.obssop.pib.postlogon.api.model.create.FieldError;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Single source of truth for one database column: type, limits, nullability, default,
 * enumeration/format rules and value normalization.
 */
public final class ColumnSpec {

    private static final int TEXT_MAX_BYTES = 65535;
    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter
            .ofPattern("uuuu-MM-dd", Locale.ROOT).withResolverStyle(ResolverStyle.STRICT);
    private static final DateTimeFormatter[] DATETIME_FORMATTERS = {
            DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm:ss", Locale.ROOT)
                    .withResolverStyle(ResolverStyle.STRICT),
            DateTimeFormatter.ofPattern("uuuu-MM-dd'T'HH:mm:ss", Locale.ROOT)
                    .withResolverStyle(ResolverStyle.STRICT)
    };
    private static final Pattern ZERO_DATE = Pattern.compile("^[-0]+$");

    private final String name;
    private final ColumnType type;
    private final int maxLength;
    private final int precision;
    private final int scale;
    private final boolean required;
    private final boolean nullable;
    private final String defaultValue;
    private final Set<String> allowedValues;
    private final Map<String, String> enumAliases;
    private final String pattern;
    private final long min;
    private final long max;
    private final boolean caseInsensitiveEnum;

    public ColumnSpec(String name, ColumnType type, int maxLength, boolean required, boolean nullable,
                      String defaultValue, Set<String> allowedValues, String pattern,
                      int precision, int scale, long min, long max) {
        this(name, type, maxLength, required, nullable, defaultValue, allowedValues,
                Map.of(), pattern, precision, scale, min, max, false);
    }

    public ColumnSpec(String name, ColumnType type, int maxLength, boolean required, boolean nullable,
                      String defaultValue, Set<String> allowedValues, Map<String, String> enumAliases,
                      String pattern, int precision, int scale, long min, long max,
                      boolean caseInsensitiveEnum) {
        this.name = name;
        this.type = type;
        this.maxLength = maxLength;
        this.required = required;
        this.nullable = nullable;
        this.defaultValue = defaultValue;
        this.allowedValues = allowedValues == null ? Set.of() : Set.copyOf(allowedValues);
        this.enumAliases = enumAliases == null ? Map.of() : Map.copyOf(enumAliases);
        this.pattern = pattern;
        this.precision = precision;
        this.scale = scale;
        this.min = min;
        this.max = max;
        this.caseInsensitiveEnum = caseInsensitiveEnum;
    }

    public static ColumnSpec id() {
        return new ColumnSpec("id", ColumnType.LONG, 0, false, false, null, null, null,
                0, 0, 1L, Long.MAX_VALUE);
    }

    public static ColumnSpec createdAt() {
        return new ColumnSpec("created_at", ColumnType.DATETIME, 0, false, false, null, null, null,
                0, 0, 0L, 0L);
    }

    public static ColumnSpec updatedAt() {
        return new ColumnSpec("updated_at", ColumnType.DATETIME, 0, false, false, null, null, null,
                0, 0, 0L, 0L);
    }

    public static ColumnSpec requiredString(String name, int maxLength) {
        return new ColumnSpec(name, ColumnType.STRING, maxLength, true, false, null, null, null,
                0, 0, 0L, 0L);
    }

    public static ColumnSpec requiredPattern(String name, int maxLength, String pattern) {
        return new ColumnSpec(name, ColumnType.STRING, maxLength, true, false, null, null, pattern,
                0, 0, 0L, 0L);
    }

    public static ColumnSpec stringWithDefault(String name, int maxLength, String defaultValue) {
        return new ColumnSpec(name, ColumnType.STRING, maxLength, false, false, defaultValue,
                null, null, 0, 0, 0L, 0L);
    }

    public static ColumnSpec stringNullable(String name, int maxLength) {
        return new ColumnSpec(name, ColumnType.STRING, maxLength, false, true, null, null, null,
                0, 0, 0L, 0L);
    }

    public static ColumnSpec patternWithDefault(String name, int maxLength, String defaultValue,
                                                String pattern) {
        return new ColumnSpec(name, ColumnType.STRING, maxLength, false, false, defaultValue,
                null, pattern, 0, 0, 0L, 0L);
    }

    public static ColumnSpec patternNullable(String name, int maxLength, String pattern) {
        return new ColumnSpec(name, ColumnType.STRING, maxLength, false, true, null,
                null, pattern, 0, 0, 0L, 0L);
    }

    public static ColumnSpec requiredEnum(String name, int maxLength, Set<String> allowedValues) {
        return new ColumnSpec(name, ColumnType.ENUM, maxLength, true, false, null,
                allowedValues, null, 0, 0, 0L, 0L);
    }

    public static ColumnSpec enumWithDefault(String name, int maxLength, String defaultValue,
                                             Set<String> allowedValues) {
        return new ColumnSpec(name, ColumnType.ENUM, maxLength, false, false, defaultValue,
                allowedValues, null, 0, 0, 0L, 0L);
    }

    public static ColumnSpec charWithDefault(String name, String defaultValue,
                                             Set<String> allowedValues) {
        return new ColumnSpec(name, ColumnType.CHAR, 1, false, false, defaultValue,
                allowedValues, null, 0, 0, 0L, 0L);
    }

    public static ColumnSpec dateNullable(String name) {
        return new ColumnSpec(name, ColumnType.DATE, 0, false, true, null, null, null,
                0, 0, 0L, 0L);
    }

    public static ColumnSpec intWithDefault(String name, String defaultValue, long min, long max) {
        return new ColumnSpec(name, ColumnType.INT, 0, false, false, defaultValue, null, null,
                0, 0, min, max);
    }

    public static ColumnSpec longWithDefault(String name, String defaultValue, long min, long max) {
        return new ColumnSpec(name, ColumnType.LONG, 0, false, false, defaultValue, null, null,
                0, 0, min, max);
    }

    public static ColumnSpec decimalWithDefault(String name, String defaultValue,
                                                int precision, int scale) {
        return new ColumnSpec(name, ColumnType.DECIMAL, 0, false, false, defaultValue, null, null,
                precision, scale, 0L, 0L);
    }

    public static ColumnSpec textNullable(String name) {
        return new ColumnSpec(name, ColumnType.TEXT, TEXT_MAX_BYTES, false, true, null,
                null, null, 0, 0, 0L, 0L);
    }

    /**
     * Validates one raw JSON value and returns the normalized value ready for JDBC binding.
     *
     * @param raw value from the request body; may be {@code null}
     * @return normalized value ({@code String}, {@code LocalDate}, {@code LocalDateTime},
     *         {@code Integer}, {@code Long}, {@code BigDecimal} or {@code null})
     * @throws CreateApiException with a single {@link FieldError} on any rule violation
     */
    public Object validateAndNormalize(Object raw) {
        if (raw == null) {
            if (nullable) {
                return null;
            }
            if (required) {
                throw error("REQUIRED", name + " is required");
            }
            throw error("INVALID_TYPE", name + " must not be null (column has a DEFAULT value)");
        }
        if (required && raw instanceof String text && text.isBlank()) {
            throw error("REQUIRED", name + " is required");
        }
        return switch (type) {
            case STRING, CHAR, ENUM -> normalizeString(raw);
            case TEXT -> normalizeText(raw);
            case DATE -> normalizeDate(raw);
            case DATETIME -> normalizeDateTime(raw);
            case INT, LONG -> normalizeInteger(raw);
            case DECIMAL -> normalizeDecimal(raw);
        };
    }

    private String normalizeString(Object raw) {
        if (!(raw instanceof String value)) {
            throw error("INVALID_TYPE", name + " must be a string");
        }
        if (maxLength > 0 && value.length() > maxLength) {
            throw error("INVALID_LENGTH", name + " must not exceed " + maxLength + " characters");
        }
        if (pattern != null && !pattern.isEmpty() && !Pattern.matches(pattern, value)) {
            throw error("INVALID_FORMAT", name + " has an invalid format");
        }
        if (!allowedValues.isEmpty()) {
            String candidate = caseInsensitiveEnum ? value.toUpperCase(Locale.ROOT) : value;
            candidate = enumAliases.getOrDefault(candidate, candidate);
            if (!allowedValues.contains(candidate)) {
                throw error("INVALID_ENUM", name + " must be one of " + allowedValues);
            }
            return candidate;
        }
        return value;
    }

    private String normalizeText(Object raw) {
        if (!(raw instanceof String value)) {
            throw error("INVALID_TYPE", name + " must be a string");
        }
        if (value.getBytes(StandardCharsets.UTF_8).length > maxLength) {
            throw error("INVALID_LENGTH", name + " must not exceed " + maxLength + " UTF-8 bytes");
        }
        return value;
    }

    private Object normalizeDate(Object raw) {
        if (raw == null) {
            return null;
        }
        if (raw instanceof String text) {
            if (text.isBlank() || ZERO_DATE.matcher(text).matches()) {
                return null;
            }
            try {
                return LocalDate.parse(text, DATE_FORMATTER);
            } catch (DateTimeParseException ex) {
                throw error("INVALID_DATE", name + " must be a valid yyyy-MM-dd date");
            }
        }
        if (raw instanceof LocalDate date) {
            return date;
        }
        throw error("INVALID_TYPE", name + " must be a date string yyyy-MM-dd");
    }

    private Object normalizeDateTime(Object raw) {
        if (raw instanceof LocalDateTime dateTime) {
            return dateTime;
        }
        if (!(raw instanceof String text)) {
            throw error("INVALID_DATETIME", name + " must be yyyy-MM-dd HH:mm:ss or yyyy-MM-dd'T'HH:mm:ss");
        }
        for (DateTimeFormatter formatter : DATETIME_FORMATTERS) {
            try {
                return LocalDateTime.parse(text, formatter);
            } catch (DateTimeParseException ignored) {
                // Try the next accepted local datetime format.
            }
        }
        throw error("INVALID_DATETIME", name + " must be yyyy-MM-dd HH:mm:ss or yyyy-MM-dd'T'HH:mm:ss");
    }

    private Object normalizeInteger(Object raw) {
        if (!(raw instanceof Integer || raw instanceof Long)) {
            throw error("INVALID_TYPE", name + " must be a JSON integer");
        }
        long value = ((Number) raw).longValue();
        if (value < min || value > max) {
            throw error("INVALID_RANGE", name + " must be between " + min + " and " + max);
        }
        return type == ColumnType.INT ? (int) value : value;
    }

    private BigDecimal normalizeDecimal(Object raw) {
        BigDecimal value;
        if (raw instanceof BigDecimal decimal) {
            value = decimal;
        } else if (raw instanceof Double || raw instanceof Float) {
            double number = ((Number) raw).doubleValue();
            if (!Double.isFinite(number)) {
                throw error("INVALID_TYPE", name + " must be a finite decimal number");
            }
            value = BigDecimal.valueOf(number);
        } else if (raw instanceof Number number) {
            value = BigDecimal.valueOf(number.longValue());
        } else if (raw instanceof String text) {
            try {
                value = new BigDecimal(text.trim());
            } catch (NumberFormatException ex) {
                throw error("INVALID_TYPE", name + " must be a decimal number");
            }
        } else {
            throw error("INVALID_TYPE", name + " must be a decimal number");
        }
        if (value.signum() < 0) {
            throw error("INVALID_RANGE", name + " must be >= 0 and scale <= " + scale);
        }
        BigDecimal stripped = value.stripTrailingZeros();
        if (stripped.scale() > scale) {
            throw error("INVALID_SCALE", name + " must have at most " + scale + " decimal places");
        }
        if (stripped.precision() - stripped.scale() > precision - scale) {
            throw error("INVALID_RANGE", name + " exceeds DECIMAL(" + precision + "," + scale + ")");
        }
        return value.setScale(scale, java.math.RoundingMode.UNNECESSARY);
    }

    private CreateApiException error(String code, String message) {
        return CreateApiException.badRequest(List.of(new FieldError(name, code, message)));
    }

    public String getName() {
        return name;
    }

    public ColumnType getType() {
        return type;
    }

    public int getMaxLength() {
        return maxLength;
    }

    public int getPrecision() {
        return precision;
    }

    public int getScale() {
        return scale;
    }

    public boolean isRequired() {
        return required;
    }

    public boolean isNullable() {
        return nullable;
    }

    public boolean hasDefault() {
        return defaultValue != null;
    }

    public String getDefaultValue() {
        return defaultValue;
    }

    public Set<String> getAllowedValues() {
        return allowedValues;
    }

    public Map<String, String> getEnumAliases() {
        return enumAliases;
    }

    public String getPattern() {
        return pattern;
    }

    public long getMin() {
        return min;
    }

    public long getMax() {
        return max;
    }

    public boolean isCaseInsensitiveEnum() {
        return caseInsensitiveEnum;
    }

    /** Human-readable column descriptor used in validation error messages. */
    public String describe() {
        Map<String, Object> info = new LinkedHashMap<>();
        info.put("type", type.name());
        if (maxLength > 0) {
            info.put("maxLength", maxLength);
        }
        if (precision > 0) {
            info.put("precision", precision);
            info.put("scale", scale);
        }
        if (required) {
            info.put("required", true);
        }
        if (nullable) {
            info.put("nullable", true);
        }
        if (defaultValue != null) {
            info.put("default", defaultValue);
        }
        if (!allowedValues.isEmpty()) {
            info.put("allowedValues", allowedValues);
        }
        if (pattern != null) {
            info.put("pattern", pattern);
        }
        return info.toString();
    }
}
