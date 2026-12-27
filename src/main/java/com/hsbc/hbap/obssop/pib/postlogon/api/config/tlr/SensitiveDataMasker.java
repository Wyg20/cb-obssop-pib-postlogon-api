package com.hsbc.hbap.obssop.pib.postlogon.api.config.tlr;

import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

/** Masks sensitive demo fields before TLR logging. */
@Component
public class SensitiveDataMasker {

    private static final Pattern JSON_FIELD = Pattern.compile(
            "\"(permEid|permNetId|token|password|addressLine1|externalId|apiKey|api_key)\"\\s*:\\s*\"([^\"]*)\"");

    private final TlrProperties properties;

    public SensitiveDataMasker(TlrProperties properties) {
        this.properties = properties;
    }

    public String maskPermEid(String permEid) {
        if (!properties.isMaskEnabled() || permEid == null || permEid.length() <= 2) {
            return permEid == null ? "" : permEid;
        }
        return permEid.charAt(0) + "*".repeat(permEid.length() - 2) + permEid.charAt(permEid.length() - 1);
    }

    public String maskRequestId(String requestId) {
        if (!properties.isMaskEnabled() || requestId == null || requestId.length() <= 4) {
            return requestId == null ? "" : requestId;
        }
        return "****" + requestId.substring(requestId.length() - 4);
    }

    public String maskJson(String payload) {
        if (!properties.isMaskEnabled() || payload == null || payload.isBlank()) {
            return payload == null ? "" : payload;
        }
        String truncated = payload.length() > 4096 ? payload.substring(0, 4096) + "...[truncated]" : payload;
        Matcher matcher = JSON_FIELD.matcher(truncated);
        StringBuilder builder = new StringBuilder();
        int last = 0;
        while (matcher.find()) {
            builder.append(truncated, last, matcher.start());
            String field = matcher.group(1);
            builder.append('"').append(field).append("\":\"").append(maskValue(field, matcher.group(2)))
                    .append('"');
            last = matcher.end();
        }
        builder.append(truncated, last, truncated.length());
        return builder.toString();
    }

    private String maskValue(String field, String value) {
        if ("permEid".equals(field) || "permNetId".equals(field)) {
            return maskPermEid(value);
        }
        return "******";
    }
}
