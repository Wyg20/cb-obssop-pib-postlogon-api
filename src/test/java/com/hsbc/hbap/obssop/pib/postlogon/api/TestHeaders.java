package com.hsbc.hbap.obssop.pib.postlogon.api;

import java.util.LinkedHashMap;
import java.util.Map;

/** Shared HSBC header builders for API unit and MockMvc tests. */
public final class TestHeaders {

    public static Map<String, String> hbap(String channel) {
        Map<String, String> headers = new LinkedHashMap<>();
        headers.put("X-HSBC-Chnl-Group-Member", "HBAP");
        headers.put("X-HSBC-Channel-Id", channel);
        headers.put("X-HSBC-Request-Correlation-Id", "req-hbap-001");
        headers.put("X-HSBC-Source-System-Id", "PIB.DEMO");
        headers.put("X-HSBC-SamI3", "I3");
        headers.put("X-HSBC-Src-User-Agent", "curl");
        headers.put("X-HSBC-Src-Device-Id", "device-001");
        headers.put("X-HSBC-Chnl-Country-Code", "HK");
        headers.put("X-HSBC-Locale", "en_HK");
        return headers;
    }

    public static Map<String, String> hase() {
        Map<String, String> headers = new LinkedHashMap<>();
        headers.put("X-HSBC-Chnl-Group-Member", "HASE");
        headers.put("X-HSBC-Channel-Id", "HASE");
        headers.put("X-HSBC-Request-Correlation-Id", "req-hase-001");
        headers.put("X-HSBC-Chnl-Country-Code", "HK");
        headers.put("X-HSBC-SamI3", "I3");
        headers.put("X-HSBC-Consumer-Id", "consumer-001");
        return headers;
    }

    public static String body(String permEid, String namespace) {
        return "{\"permEid\":\"" + permEid + "\",\"nameSpaceName\":\"" + namespace + "\"}";
    }

    private TestHeaders() {
    }
}
