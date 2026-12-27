package com.hsbc.hbap.obssop.pib.postlogon.api.model.create;

import java.util.Map;

/** 201 response containing the generated id, table name and the committed database row. */
public record CreateResponse(String code, long id, String table, Map<String, Object> data) {
}
