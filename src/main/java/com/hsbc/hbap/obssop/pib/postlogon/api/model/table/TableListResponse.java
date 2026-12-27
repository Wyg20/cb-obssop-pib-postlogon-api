package com.hsbc.hbap.obssop.pib.postlogon.api.model.table;

import java.util.List;
import java.util.Map;

/** Isomorphic extension of CreateResponse for paged table browsing. */
public record TableListResponse(String code, String table, List<Map<String, Object>> items,
                                int page, int size, long total) {
}
