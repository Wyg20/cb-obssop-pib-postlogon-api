package com.hsbc.hbap.obssop.pib.postlogon.api.model.table;

import com.hsbc.hbap.obssop.pib.postlogon.api.model.create.CreateTableSpec;
import java.util.Map;

/** Fully whitelisted list query; every identifier comes from CreateTableSpec. */
public record TableQuery(CreateTableSpec spec, int page, int size, String sortColumn,
                         String sortDirection, Map<String, Object> filters) {
}
