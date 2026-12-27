package com.hsbc.hbap.obssop.pib.postlogon.api.model.create;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Compile-time specification of the six writable tables. Column declarations mirror
 * {@code sql/pib-schema.sql} in exact DDL order and drive validation, INSERT/SELECT SQL
 * generation and unique-key resolution.
 */
public enum CreateTableSpec {

    CHANNEL_BANK_MAPPING("/channel-bank-mapping", "pib_channel_bank_mapping",
            List.of(
                    ColumnSpec.id(),
                    ColumnSpec.requiredEnum("channel", 16, Set.of("HBAP", "AMH", "HASE")),
                    ColumnSpec.requiredPattern("bank_number", 8, "^[0-9]{4}$"),
                    ColumnSpec.requiredEnum("namespace_name", 16, Set.of("HBAP", "HASE", "AMH")),
                    enabledColumn(),
                    ColumnSpec.createdAt()
            ),
            Map.of("uk_channel_namespace", List.of("channel", "namespace_name"))),

    CUSTOMER_PROFILE("/customer-profile", "pib_customer_profile",
            List.of(
                    ColumnSpec.id(),
                    ColumnSpec.requiredPattern("perm_eid", 10, "^E[0-9]{9}$"),
                    ColumnSpec.requiredPattern("bank_number", 8, "^[0-9]{4}$"),
                    ColumnSpec.enumWithDefault("channel_indicator", 8, "N", Rules.YN),
                    customerStatusColumn(),
                    ColumnSpec.charWithDefault("registration_flag", "Y", Rules.YN),
                    ColumnSpec.patternWithDefault("registration_handler", 8, "8", "^[0-9]{0,8}$"),
                    ColumnSpec.dateNullable("suspend_start_date"),
                    ColumnSpec.dateNullable("suspend_end_date"),
                    ColumnSpec.stringWithDefault("internal_customer_number", 32, ""),
                    ColumnSpec.enumWithDefault("specific_customer_indicator", 8, "0", Rules.ZERO_ONE),
                    ColumnSpec.patternWithDefault("country_or_region_code", 8, "HK", "^[A-Z0-9]{2,8}$"),
                    ColumnSpec.stringWithDefault("segment_codes", 32, "  "),
                    ColumnSpec.patternWithDefault("wmc_indicator", 8, "N", "^[A-Z0-9=]{0,8}$"),
                    ColumnSpec.stringWithDefault("post_reg_action_flag", 64, ""),
                    ColumnSpec.enumWithDefault("related_flag", 8, "N", Rules.YN),
                    ColumnSpec.createdAt(),
                    ColumnSpec.updatedAt()
            ),
            Map.of("uk_perm_bank", List.of("perm_eid", "bank_number"))),

    ACCOUNT("/account", "pib_account",
            List.of(
                    ColumnSpec.id(),
                    ColumnSpec.requiredString("account_id", 32),
                    ColumnSpec.requiredPattern("perm_eid", 10, "^E[0-9]{9}$"),
                    ColumnSpec.requiredPattern("bank_number", 8, "^[0-9]{4}$"),
                    ColumnSpec.requiredEnum("product_type", 24, Rules.PRODUCT_TYPES),
                    ColumnSpec.enumWithDefault("product_type_code", 8, "C",
                            Set.of("C", "F", "P", "T", "R", "A", "M", "W", "L", "Q")),
                    ColumnSpec.enumWithDefault("account_type", 8, "",
                            Set.of("", "A", "B", "C", "SAV", "CUA", "GLD", "FCY", "TMD")),
                    ColumnSpec.stringWithDefault("account_sub_type", 8, ""),
                    ColumnSpec.stringWithDefault("account_portfolio_type", 8, ""),
                    ColumnSpec.stringNullable("profile_account_status", 16),
                    ColumnSpec.requiredEnum("account_status", 24,
                            Set.of("ACTIVE", "DORMANT", "CLOSED", "BLOCKED", "NOT_APPLICABLE")),
                    ColumnSpec.enumWithDefault("channel_indicator", 8, "N", Rules.YN),
                    ColumnSpec.enumWithDefault("specific_customer_indicator", 8, "0", Rules.ZERO_ONE),
                    ColumnSpec.stringWithDefault("collateral_indicator", 8, ""),
                    ColumnSpec.enumWithDefault("gw_indicator", 8, "", Set.of("", "G")),
                    ColumnSpec.enumWithDefault("tmd_code", 8, "", Set.of("", "S", "B")),
                    ColumnSpec.enumWithDefault("activation_status", 8, "1", Set.of("1", "8")),
                    ColumnSpec.patternWithDefault("currency", 3, "HKD", "^[A-Z]{3}$"),
                    ColumnSpec.decimalWithDefault("balance", "0.00", 20, 2),
                    ColumnSpec.stringWithDefault("nickname", 128, ""),
                    ColumnSpec.enumWithDefault("related_flag", 8, "N", Rules.YN),
                    ColumnSpec.stringWithDefault("package_code", 32, ""),
                    ColumnSpec.stringWithDefault("group_number", 32, ""),
                    ColumnSpec.patternWithDefault("reference_ccy_code", 3, "HKD", "^[A-Z]{3}$"),
                    ColumnSpec.stringWithDefault("portfolio_id", 32, ""),
                    ColumnSpec.stringWithDefault("transaction_authority", 8, ""),
                    ColumnSpec.enumWithDefault("self_name_flag", 8, "Y", Rules.YN),
                    ColumnSpec.enumWithDefault("equity_flag", 8, "N", Rules.YN),
                    ColumnSpec.enumWithDefault("transfer_fee_flag", 8, "N", Rules.YN),
                    ColumnSpec.stringWithDefault("information_time_format_code", 16, ""),
                    ColumnSpec.stringWithDefault("fi_product_description", 64, ""),
                    ColumnSpec.intWithDefault("display_order", "0",
                            Integer.MIN_VALUE, Integer.MAX_VALUE),
                    ColumnSpec.createdAt()
            ),
            Map.of("uk_account_perm", List.of("account_id", "perm_eid"))),

    ACCOUNT_PACKAGE("/account-package", "pib_account_package",
            List.of(
                    ColumnSpec.id(),
                    ColumnSpec.requiredString("package_code", 32),
                    ColumnSpec.requiredPattern("perm_eid", 10, "^E[0-9]{9}$"),
                    ColumnSpec.requiredString("package_type", 32),
                    ColumnSpec.requiredEnum("package_status", 16, Set.of("ACTIVE", "ERROR")),
                    ColumnSpec.stringWithDefault("group_number", 32, ""),
                    ColumnSpec.patternWithDefault("reference_ccy_code", 3, "HKD", "^[A-Z]{3}$"),
                    ColumnSpec.stringWithDefault("payload", 1024, ""),
                    ColumnSpec.createdAt()
            ),
            Map.of("uk_package_perm", List.of("package_code", "perm_eid"))),

    NICKNAME_RULE("/nickname-rule", "pib_nickname_rule",
            List.of(
                    ColumnSpec.id(),
                    ColumnSpec.requiredString("group_key", 64),
                    ColumnSpec.requiredEnum("channel", 16, Set.of("HBAP", "HASE")),
                    ColumnSpec.requiredString("rule_template", 128),
                    ColumnSpec.stringWithDefault("default_package_code", 32, ""),
                    enabledColumn(),
                    ColumnSpec.intWithDefault("priority", "0",
                            Integer.MIN_VALUE, Integer.MAX_VALUE),
                    ColumnSpec.createdAt()
            ),
            Map.of("uk_group_channel_priority", List.of("group_key", "channel", "priority"))),

    BUSINESS_JOURNAL("/business-journal", "pib_business_journal",
            List.of(
                    ColumnSpec.id(),
                    ColumnSpec.requiredString("request_id", 64),
                    ColumnSpec.patternWithDefault("perm_eid", 10, "", "^E[0-9]{9}$"),
                    ColumnSpec.requiredEnum("channel", 16, Set.of("HBAP", "AMH", "HASE")),
                    ColumnSpec.requiredEnum("event_type", 24,
                            Set.of("LOGON_SUCCESS", "LOGON_FAILURE")),
                    ColumnSpec.requiredEnum("result_status", 24, Set.of("SUCCESS", "FAILURE")),
                    ColumnSpec.stringWithDefault("error_code", 64, ""),
                    ColumnSpec.textNullable("message_body"),
                    ColumnSpec.longWithDefault("duration_ms", "0", 0L, Long.MAX_VALUE),
                    ColumnSpec.createdAt()
            ),
            Map.of());

    /** Lazy holder so enum constants can safely reference shared rule sets during construction. */
    private static final class Rules {
        private static final Set<String> YN = Set.of("Y", "N");
        private static final Set<String> ZERO_ONE = Set.of("0", "1");
        private static final Set<String> PRODUCT_TYPES = Set.of(
                "DEPOSIT", "INVESTMENT", "ACCOUNT_PACKAGE", "MULTI_CURRENCY", "GOLD",
                "LOAN", "PRIVATE_BANK", "PASSBOOK", "TIME_DEPOSIT");
    }

    private final String path;
    private final String table;
    private final List<ColumnSpec> columns;
    private final Map<String, List<String>> uniqueKeys;
    private final Map<String, ColumnSpec> columnByName;
    private final String selectByIdSql;

    /** The 13 DB-maintained columns across the six tables: 6 id + 6 created_at + 1 updated_at. */
    private static final Set<String> AUTO_COLUMNS = Set.of("id", "created_at", "updated_at");

    CreateTableSpec(String path, String table, List<ColumnSpec> columns,
                    Map<String, List<String>> uniqueKeys) {
        this.path = path;
        this.table = table;
        this.columns = List.copyOf(columns);
        this.uniqueKeys = Map.copyOf(uniqueKeys);
        Map<String, ColumnSpec> lookup = new LinkedHashMap<>();
        for (ColumnSpec column : this.columns) {
            lookup.put(column.getName(), column);
        }
        this.columnByName = Map.copyOf(lookup);
        String columnList = this.columns.stream().map(ColumnSpec::getName)
                .collect(Collectors.joining(", "));
        this.selectByIdSql = "SELECT " + columnList + " FROM " + table + " WHERE id = :id";
    }

    private static ColumnSpec enabledColumn() {
        return new ColumnSpec("enabled", ColumnType.CHAR, 1, false, false, "Y", Rules.YN,
                Map.of(), null, 0, 0, 0L, 0L, true);
    }

    private static ColumnSpec customerStatusColumn() {
        return new ColumnSpec("customer_status", ColumnType.ENUM, 16, true, false, null,
                Set.of("R", "D", "S"),
                Map.of("REGISTERED", "R", "DELETED", "D", "SUSPENDED", "S"),
                null, 0, 0, 0L, 0L, true);
    }

    /** Resolves an enum constant from its endpoint sub-path. */
    public static CreateTableSpec fromPath(String path) {
        return Arrays.stream(values())
                .filter(spec -> spec.path.equals(path))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Unknown create path: " + path));
    }

    public Optional<ColumnSpec> findColumn(String name) {
        return Optional.ofNullable(columnByName.get(name));
    }

    /** Builds a parameterized INSERT using only spec-declared columns, in DDL order. */
    public String insertSql(Set<String> includedColumns) {
        String columnList = columns.stream()
                .map(ColumnSpec::getName)
                .filter(includedColumns::contains)
                .collect(Collectors.joining(", "));
        if (columnList.isEmpty()) {
            throw new IllegalStateException("No valid columns for INSERT into " + table);
        }
        String placeholders = columns.stream()
                .map(ColumnSpec::getName)
                .filter(includedColumns::contains)
                .map(name -> ":" + name)
                .collect(Collectors.joining(", "));
        return "INSERT INTO " + table + " (" + columnList + ") VALUES (" + placeholders + ")";
    }

    public String selectByIdSql() {
        return selectByIdSql;
    }

    /** Returns the unique-key name whose columns are all present in the given set, or null. */
    public String uniqueKeyForColumns(Set<String> columns) {
        String best = null;
        int bestSize = -1;
        for (Map.Entry<String, List<String>> entry : uniqueKeys.entrySet()) {
            if (columns.containsAll(entry.getValue()) && entry.getValue().size() > bestSize) {
                best = entry.getKey();
                bestSize = entry.getValue().size();
            }
        }
        return best;
    }

    /** Resolves an enum constant from its physical table name; unknown names are rejected. */
    public static CreateTableSpec fromTable(String table) {
        return Arrays.stream(values())
                .filter(spec -> spec.table.equals(table))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Unknown table: " + table));
    }

    /** True for the DB-maintained columns that a PUT must never write. */
    public boolean isAutoColumn(String name) {
        return AUTO_COLUMNS.contains(name);
    }

    /** Builds a parameterized UPDATE; only whitelisted, non-auto columns may be included. */
    public String updateSql(Set<String> includedColumns) {
        String assignments = columns.stream()
                .map(ColumnSpec::getName)
                .filter(includedColumns::contains)
                .filter(name -> !isAutoColumn(name))
                .map(name -> name + " = :" + name)
                .collect(Collectors.joining(", "));
        if (assignments.isEmpty()) {
            throw new IllegalStateException("No updatable columns for " + table);
        }
        return "UPDATE " + table + " SET " + assignments + " WHERE id = :id";
    }

    public String deleteByIdSql() {
        return "DELETE FROM " + table + " WHERE id = :id";
    }

    public String countSql() {
        return "SELECT COUNT(*) FROM " + table;
    }

    /**
     * Builds a WHERE fragment for already-whitelisted filters. Column names come from the
     * spec and values are represented only as named parameters ({@code :f_<column>}).
     */
    public String filterSql(Map<String, Object> filters) {
        if (filters == null || filters.isEmpty()) {
            return "";
        }
        StringBuilder sql = new StringBuilder(" WHERE ");
        int index = 0;
        for (String name : filters.keySet()) {
            if (findColumn(name).isEmpty()) {
                throw new IllegalArgumentException("Unknown filter column: " + name);
            }
            if (index > 0) {
                sql.append(" AND ");
            }
            sql.append(name).append(" = :f_").append(name);
            index++;
        }
        return sql.toString();
    }

    /** SELECT of all spec columns with whitelisted ORDER BY and parameterized pagination. */
    public String selectPageSql(String sortColumn, String direction) {
        return selectPageSql(sortColumn, direction, Map.of());
    }

    /** SELECT with an optional spec-generated WHERE fragment before ORDER BY. */
    public String selectPageSql(String sortColumn, String direction, Map<String, Object> filters) {
        if (findColumn(sortColumn).isEmpty()) {
            throw new IllegalArgumentException("Unknown sort column: " + sortColumn);
        }
        if (!"ASC".equals(direction) && !"DESC".equals(direction)) {
            throw new IllegalArgumentException("Invalid sort direction: " + direction);
        }
        String columnList = columns.stream().map(ColumnSpec::getName)
                .collect(Collectors.joining(", "));
        return "SELECT " + columnList + " FROM " + table
                + filterSql(filters)
                + " ORDER BY " + sortColumn + " " + direction
                + " LIMIT :limit OFFSET :offset";
    }

    public String getPath() {
        return path;
    }

    public String getTable() {
        return table;
    }

    public List<ColumnSpec> getColumns() {
        return columns;
    }

    public Map<String, List<String>> getUniqueKeys() {
        return uniqueKeys;
    }
}
