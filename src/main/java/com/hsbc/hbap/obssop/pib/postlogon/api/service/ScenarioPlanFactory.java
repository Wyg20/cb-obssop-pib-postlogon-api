package com.hsbc.hbap.obssop.pib.postlogon.api.service;

import com.hsbc.hbap.obssop.pib.postlogon.api.exception.CreateApiException;
import com.hsbc.hbap.obssop.pib.postlogon.api.model.create.FieldError;
import com.hsbc.hbap.obssop.pib.postlogon.api.model.scenario.SampleRequest;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;
import org.springframework.stereotype.Component;

/**
 * Builds every value the six-step orchestrator needs: canonical channel, authoritative
 * bank number / namespace, unique suffixes, the six payloads, the account batch and the
 * executable logon / Postman / cURL samples. No secrets are ever rendered.
 */
@Component
public class ScenarioPlanFactory {

    private static final String HBAP = "HBAP";
    private static final String HASE = "HASE";
    private static final String AMH = "AMH";
    private static final String HBAP_BANK = "0004";
    private static final String HASE_BANK = "0024";
    private static final String KEY_PLACEHOLDER = "<SET_PIB_WRITE_API_KEY>";
    private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss", Locale.ROOT);
    private static final AtomicLong SEQUENCE = new AtomicLong(System.currentTimeMillis() % 1000L);
    private static final int ACCOUNT_COUNT = 6;

    /** Canonicalizes the optional channel: null/blank/AMH -> HBAP, HASE -> HASE. */
    public String normalizeChannel(String raw) {
        String candidate = raw == null ? "" : raw.trim().toUpperCase(Locale.ROOT);
        if (candidate.isEmpty() || AMH.equals(candidate) || HBAP.equals(candidate)) {
            return HBAP;
        }
        if (HASE.equals(candidate)) {
            return HASE;
        }
        throw CreateApiException.badRequest(List.of(new FieldError("channel", "INVALID_ENUM",
                "channel must be HBAP, AMH or HASE")));
    }

    public String bankNumberOf(String channel) {
        return HASE.equalsIgnoreCase(channel) ? HASE_BANK : HBAP_BANK;
    }

    public String namespaceOf(String channel) {
        return HASE.equalsIgnoreCase(channel) ? HASE : HBAP;
    }

    /** Unique request id, also stored in pib_business_journal.request_id (<=64 chars). */
    public String newRequestId() {
        return "PRV-" + LocalDateTime.now().format(STAMP) + "-" + newUniqueSuffix();
    }

    /** Nine-digit numeric suffix: fits ^E[0-9]{9}$ and every 32/64-char code column. */
    public String newUniqueSuffix() {
        long value = (System.currentTimeMillis() % 1_000_000L) * 1000L
                + Math.floorMod(SEQUENCE.incrementAndGet(), 1000L);
        return String.format(Locale.ROOT, "%09d", value);
    }

    public String permEidOf(String suffix) {
        return "E" + suffix;
    }

    public String packageCodeOf(String suffix) {
        return "PKG_P" + suffix;
    }

    public String groupKeyOf(String permEid, String channel) {
        return permEid + "_" + normalizeChannel(channel);
    }

    /**
     * Strict six-step payload order matching {@code ProvisionStep}. The step-3 payload is
     * the first account row; {@link #accountPayloads(String, String)} supplies the full batch.
     */
    public List<Map<String, Object>> payloads(String channel, String requestId, String suffix) {
        String canonical = normalizeChannel(channel);
        List<Map<String, Object>> result = new ArrayList<>();
        result.add(mappingPayload(canonical));
        result.add(profilePayload(canonical, suffix));
        result.add(accountPayloads(canonical, suffix).get(0));
        result.add(packagePayload(canonical, suffix));
        result.add(nicknamePayload(canonical, suffix));
        result.add(journalPayload(canonical, requestId, suffix));
        return result;
    }

    /** >=5 ACTIVE accounts with NULL profile_account_status to avoid PBE5811. */
    public List<Map<String, Object>> accountPayloads(String channel, String suffix) {
        String canonical = normalizeChannel(channel);
        String bank = bankNumberOf(canonical);
        String permEid = permEidOf(suffix);
        String packageCode = packageCodeOf(suffix);
        String[] types = {"C", "F", "C", "P", "R", "M"};
        String[] products = {"DEPOSIT", "DEPOSIT", "DEPOSIT", "PASSBOOK", "INVESTMENT", "MULTI_CURRENCY"};
        List<Map<String, Object>> result = new ArrayList<>();
        for (int i = 0; i < ACCOUNT_COUNT; i++) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("account_id", "P" + suffix + String.format(Locale.ROOT, "%03d", i + 1));
            row.put("perm_eid", permEid);
            row.put("bank_number", bank);
            row.put("product_type", products[i]);
            row.put("product_type_code", types[i]);
            row.put("account_status", "ACTIVE");
            row.put("currency", i % 2 == 0 ? "HKD" : "USD");
            row.put("balance", String.valueOf(1000 + i * 250));
            row.put("nickname", "Provision Account " + (i + 1));
            row.put("package_code", packageCode);
            row.put("display_order", i + 1);
            result.add(row);
        }
        return result;
    }

    private Map<String, Object> mappingPayload(String canonical) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("channel", canonical);
        row.put("bank_number", bankNumberOf(canonical));
        row.put("namespace_name", namespaceOf(canonical));
        row.put("enabled", "Y");
        return row;
    }

    private Map<String, Object> profilePayload(String canonical, String suffix) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("perm_eid", permEidOf(suffix));
        row.put("bank_number", bankNumberOf(canonical));
        row.put("customer_status", "R");
        row.put("registration_flag", "Y");
        row.put("registration_handler", "8");
        row.put("channel_indicator", "N");
        return row;
    }

    private Map<String, Object> packagePayload(String canonical, String suffix) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("package_code", packageCodeOf(suffix));
        row.put("perm_eid", permEidOf(suffix));
        row.put("package_type", "B_MAIN");
        row.put("package_status", "ACTIVE");
        row.put("group_number", "G" + suffix);
        return row;
    }

    private Map<String, Object> nicknamePayload(String canonical, String suffix) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("group_key", groupKeyOf(permEidOf(suffix), canonical));
        row.put("channel", canonical);
        row.put("rule_template", "deposit.default");
        row.put("default_package_code", packageCodeOf(suffix));
        row.put("enabled", "Y");
        row.put("priority", 10);
        return row;
    }

    private Map<String, Object> journalPayload(String canonical, String requestId, String suffix) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("request_id", requestId);
        row.put("perm_eid", permEidOf(suffix));
        row.put("channel", canonical);
        row.put("event_type", "LOGON_SUCCESS");
        row.put("result_status", "SUCCESS");
        row.put("error_code", "");
        return row;
    }

    /** Directly executable logon sample; HBAP expects 200, HASE expects 201. */
    public SampleRequest logonSample(String channel, String permEid) {
        String canonical = normalizeChannel(channel);
        String namespace = namespaceOf(canonical);
        Map<String, String> headers = new LinkedHashMap<>();
        headers.put("Content-Type", "application/json");
        if (HASE.equals(canonical)) {
            headers.put("X-HSBC-Chnl-Group-Member", HASE);
            headers.put("X-HSBC-Channel-Id", HASE);
            headers.put("X-HSBC-Request-Correlation-Id", "provision-hase-001");
            headers.put("X-HSBC-Chnl-Country-Code", "HK");
            headers.put("X-HSBC-SamI3", "I3");
            headers.put("X-HSBC-Consumer-Id", "provision-consumer");
        } else {
            headers.put("X-HSBC-Chnl-Group-Member", HBAP);
            headers.put("X-HSBC-Channel-Id", HBAP);
            headers.put("X-HSBC-Request-Correlation-Id", "provision-hbap-001");
            headers.put("X-HSBC-Source-System-Id", "PIB.DEMO");
            headers.put("X-HSBC-SamI3", "I3");
            headers.put("X-HSBC-Src-User-Agent", "curl");
            headers.put("X-HSBC-Src-Device-Id", "provision-device");
            headers.put("X-HSBC-Chnl-Country-Code", "HK");
            headers.put("X-HSBC-Locale", "en_HK");
        }
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("permEid", permEid);
        body.put("nameSpaceName", namespace);
        StringBuilder curl = new StringBuilder("curl -X POST '{{baseUrl}}/v1/customer-logon'");
        headers.forEach((key, value) -> curl.append(" -H '").append(key).append(": ").append(value).append("'"));
        curl.append(" -d '{\"permEid\":\"").append(permEid)
                .append("\",\"nameSpaceName\":\"").append(namespace).append("\"}'");
        return new SampleRequest("POST", "/v1/customer-logon", headers, body, curl.toString(),
                HASE.equals(canonical)
                        ? "HASE 组期望 201；accounts 恒 200 项"
                        : "HBAP 组期望 200；accounts 恒 200 项");
    }

    /** Postman-friendly sample using the collection's baseUrl variable. */
    public SampleRequest postmanSample(String channel, String permEid) {
        String canonical = normalizeChannel(channel);
        String namespace = namespaceOf(canonical);
        Map<String, String> headers = new LinkedHashMap<>();
        headers.put("Content-Type", "application/json");
        headers.put("X-HSBC-Chnl-Group-Member", canonical);
        headers.put("X-HSBC-Channel-Id", canonical);
        headers.put("X-HSBC-Request-Correlation-Id", "provision-postman-001");
        headers.put("X-HSBC-Chnl-Country-Code", "HK");
        headers.put("X-HSBC-SamI3", "I3");
        if (HASE.equals(canonical)) {
            headers.put("X-HSBC-Consumer-Id", "provision-consumer");
        } else {
            headers.put("X-HSBC-Source-System-Id", "PIB.DEMO");
            headers.put("X-HSBC-Src-User-Agent", "postman");
            headers.put("X-HSBC-Src-Device-Id", "provision-device");
            headers.put("X-HSBC-Locale", "en_HK");
        }
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("permEid", permEid);
        body.put("nameSpaceName", namespace);
        return new SampleRequest("POST", "{{baseUrl}}/v1/customer-logon", headers, body, "",
                "Postman 请求样例（导入后在 Body 中粘贴 body 字段值）");
    }

    /** cURL to re-run provisioning itself; the key is a placeholder, never a real secret. */
    public String curlSample(String channel, String permEid) {
        String canonical = normalizeChannel(channel);
        return "curl -X POST '{{baseUrl}}/api/scenarios/provision'"
                + " -H 'Content-Type: application/json'"
                + " -H 'X-PIB-Api-Key: " + KEY_PLACEHOLDER + "'"
                + " -d '{\"channel\":\"" + canonical + "\"}'";
    }
}
