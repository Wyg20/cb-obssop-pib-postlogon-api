package com.hsbc.hbap.obssop.pib.postlogon.api.model;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.Map;

/** Channel-neutral error response including the 9-character BRC. */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ErrorResponse(
        String requestId,
        String errorCode,
        String brc,
        String message,
        String channel,
        String status,
        Map<String, Object> details
) {
}
