package com.hsbc.hbap.obssop.pib.postlogon.api.model.scenario;

import java.util.Map;

/** Executable HTTP request sample rendered into the scenario card. */
public record SampleRequest(String method, String url, Map<String, String> headers,
                            Map<String, Object> body, String curl, String description) {
}
