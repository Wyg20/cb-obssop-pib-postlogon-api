package com.hsbc.hbap.obssop.pib.postlogon.api.assembler;

import com.hsbc.hbap.obssop.pib.postlogon.api.exception.ApiValidationException;
import com.hsbc.hbap.obssop.pib.postlogon.api.model.LogonChannelHeaders;
import com.hsbc.hbap.obssop.pib.postlogon.api.model.LogonRequest;
import com.hsbc.hbap.obssop.pib.service.model.LogonCommand;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

/**
 * Fixed 6-step validation chain:
 * validateGroupMember -> validateNamespace -> validateRequestBody
 * -> commonHeaders -> channelHeaders -> toServiceRequest.
 */
@Component
public class LogonRequestAssembler {

    private static final Pattern PERM_EID_PATTERN = Pattern.compile("^E[0-9]{9}$");
    private static final Pattern CORRELATION_ID_PATTERN = Pattern.compile("^[A-Za-z0-9-]{1,36}$");
    private static final Pattern SOURCE_SYSTEM_PATTERN = Pattern.compile("^[A-Za-z0-9._-]{1,64}$");
    private static final Pattern CHANNEL_ID_PATTERN = Pattern.compile("^[A-Za-z0-9]+$");
    private static final Pattern COUNTRY_CODE_PATTERN = Pattern.compile("^[A-Z]{2}$");
    private static final int MAX_SESSION_CORRELATION_ID = 128;

    public LogonCommand assembleRequest(Map<String, String> rawHeaders, LogonRequest body) {
        Map<String, String> headers = normalize(rawHeaders);
        String groupMember = validateGroupMember(headers, body);
        String namespace = validateNamespace(headers, body, groupMember);
        String permEid = validateRequestBody(body);
        String requestCorrelationId = commonHeaders(headers, groupMember);
        LogonChannelHeaders channelHeaders = channelHeaders(headers, groupMember, namespace, requestCorrelationId);
        return toServiceRequest(permEid, channelHeaders, namespace);
    }

    /** Step 1: X-HSBC-Chnl-Group-Member must be HASE or HBAP and match namespace if supplied in headers. */
    public String validateGroupMember(Map<String, String> headers, LogonRequest body) {
        String groupMember = first(headers, LogonChannelHeaders.H_GROUP_MEMBER,
                LogonChannelHeaders.LEGACY_GROUP_MEMBER);
        if (groupMember == null || groupMember.isBlank()) {
            throw fail("Missing " + LogonChannelHeaders.H_GROUP_MEMBER, "groupMember", "required");
        }
        String normalized = groupMember.trim().toUpperCase(Locale.ROOT);
        if (!"HASE".equals(normalized) && !"HBAP".equals(normalized)) {
            throw fail("Invalid " + LogonChannelHeaders.H_GROUP_MEMBER + ": " + normalized,
                    "groupMember", "HASE/HBAP");
        }
        String headerNamespace = first(headers, LogonChannelHeaders.H_NAMESPACE, "nameSpaceName");
        if (headerNamespace != null && !headerNamespace.isBlank()
                && !namespaceMatchesGroup(headerNamespace.trim().toUpperCase(Locale.ROOT), normalized)) {
            throw fail("Group member does not match namespace", "groupMember", normalized);
        }
        return normalized;
    }

    /** Step 2: namespace must be supported and match the sole channel group. */
    public String validateNamespace(Map<String, String> headers, LogonRequest body, String groupMember) {
        String namespace = body == null ? "" : body.getNameSpaceName();
        if (namespace == null || namespace.isBlank()) {
            namespace = first(headers, LogonChannelHeaders.H_NAMESPACE, "nameSpaceName");
        }
        if (namespace == null || namespace.isBlank()) {
            throw fail("Missing nameSpaceName", "nameSpaceName", "required");
        }
        String normalized = namespace.trim().toUpperCase(Locale.ROOT);
        if (!"HBAP".equals(normalized) && !"HASE".equals(normalized) && !"AMH".equals(normalized)) {
            throw fail("Unsupported nameSpaceName: " + normalized, "nameSpaceName", "HBAP/HASE");
        }
        if (!namespaceMatchesGroup(normalized, groupMember)) {
            throw fail("Namespace does not match group member", "nameSpaceName", groupMember);
        }
        return normalized;
    }

    /** Step 3: body non-null, permEid hasText and matches demo account format. */
    public String validateRequestBody(LogonRequest body) {
        if (body == null || body.getPermEid() == null || body.getPermEid().isBlank()) {
            throw fail("Missing permEid", "permEid", "required");
        }
        String permEid = body.getPermEid().trim();
        if (!PERM_EID_PATTERN.matcher(permEid).matches()) {
            throw fail("Invalid permEid format", "permEid", "^E[0-9]{9}$");
        }
        return permEid;
    }

    /** Step 4: correlation headers, including strict 400 for Session-Correlation-Id > 128. */
    public String commonHeaders(Map<String, String> headers, String groupMember) {
        String requestCorrelationId = first(headers, LogonChannelHeaders.H_REQUEST_CORRELATION_ID,
                "Request-Correlation-Id");
        if (requestCorrelationId == null || !CORRELATION_ID_PATTERN.matcher(requestCorrelationId).matches()) {
            throw fail("Invalid " + LogonChannelHeaders.H_REQUEST_CORRELATION_ID,
                    LogonChannelHeaders.H_REQUEST_CORRELATION_ID, "^[A-Za-z0-9-]{1,36}$");
        }
        String sessionId = first(headers, LogonChannelHeaders.H_SESSION_CORRELATION_ID,
                "Session-Correlation-Id");
        if (sessionId != null && sessionId.length() > MAX_SESSION_CORRELATION_ID) {
            throw fail("Session correlation id exceeds 128 characters",
                    LogonChannelHeaders.H_SESSION_CORRELATION_ID, "<=128");
        }
        return requestCorrelationId;
    }

    /** Step 5: channel-specific mandatory headers. */
    public LogonChannelHeaders channelHeaders(Map<String, String> headers, String groupMember,
                                              String namespace, String requestCorrelationId) {
        String channelId = first(headers, LogonChannelHeaders.H_CHANNEL, "Channel-Id");
        String countryCode = first(headers, LogonChannelHeaders.H_COUNTRY_CODE, "Chnl-Country-Code");
        String samI3 = first(headers, LogonChannelHeaders.H_SAM_I3, "SamI3");
        String sessionId = first(headers, LogonChannelHeaders.H_SESSION_CORRELATION_ID,
                "Session-Correlation-Id");
        String srcDeviceId = first(headers, LogonChannelHeaders.H_SRC_DEVICE_ID, "Src-Device-Id");
        String consumerId = first(headers, LogonChannelHeaders.H_CONSUMER_ID, "Consumer-Id");

        String channel;
        if ("HASE".equals(groupMember)) {
            require(headers, samI3, LogonChannelHeaders.H_SAM_I3);
            require(headers, countryCode, LogonChannelHeaders.H_COUNTRY_CODE);
            require(headers, consumerId, LogonChannelHeaders.H_CONSUMER_ID);
            if (channelId != null && !channelId.isBlank() && !"HASE".equalsIgnoreCase(channelId.trim())) {
                throw fail("Channel id does not match HASE group", LogonChannelHeaders.H_CHANNEL, "HASE");
            }
            String globalChannelId = first(headers, LogonChannelHeaders.H_GLOBAL_CHANNEL_ID, "Global-Channel-Id");
            if (globalChannelId != null && !globalChannelId.isBlank()
                    && !"HASE".equalsIgnoreCase(globalChannelId.trim())) {
                throw fail("Global channel id does not match sole channel",
                        LogonChannelHeaders.H_GLOBAL_CHANNEL_ID, "HASE");
            }
            channel = "HASE";
        } else {
            String sourceSystemId = first(headers, LogonChannelHeaders.H_SOURCE_SYSTEM_ID, "Source-System-Id");
            String srcUserAgent = first(headers, LogonChannelHeaders.H_SRC_USER_AGENT, "Src-User-Agent");
            String locale = first(headers, LogonChannelHeaders.H_LOCALE, "Locale");
            require(headers, sourceSystemId, LogonChannelHeaders.H_SOURCE_SYSTEM_ID);
            require(headers, samI3, LogonChannelHeaders.H_SAM_I3);
            require(headers, srcUserAgent, LogonChannelHeaders.H_SRC_USER_AGENT);
            require(headers, srcDeviceId, LogonChannelHeaders.H_SRC_DEVICE_ID);
            require(headers, locale, LogonChannelHeaders.H_LOCALE);
            if (sourceSystemId != null && !SOURCE_SYSTEM_PATTERN.matcher(sourceSystemId.trim()).matches()) {
                throw fail("Invalid source system id", LogonChannelHeaders.H_SOURCE_SYSTEM_ID,
                        "^[A-Za-z0-9._-]{1,64}$");
            }
            if (countryCode == null || !COUNTRY_CODE_PATTERN.matcher(countryCode.trim()).matches()) {
                throw fail("Invalid country code", LogonChannelHeaders.H_COUNTRY_CODE, "^[A-Z]{2}$");
            }
            if (channelId == null || !CHANNEL_ID_PATTERN.matcher(channelId.trim()).matches()) {
                throw fail("Invalid channel id", LogonChannelHeaders.H_CHANNEL, "^[A-Za-z0-9]+$");
            }
            channel = channelId.trim().toUpperCase(Locale.ROOT);
            if (!"HBAP".equals(channel) && !"AMH".equals(channel)) {
                throw fail("Unsupported channel id", LogonChannelHeaders.H_CHANNEL, "HBAP/AMH");
            }
        }
        return new LogonChannelHeaders(groupMember, channel, namespace, requestCorrelationId,
                sessionId == null ? "" : sessionId, srcDeviceId == null ? "" : srcDeviceId,
                consumerId == null ? "" : consumerId, channelId == null ? channel : channelId.trim(),
                countryCode == null ? "" : countryCode.trim());
    }

    /** Step 6: build the channel-neutral command; only permEid and channel flow to Profile domain. */
    public LogonCommand toServiceRequest(String permEid, LogonChannelHeaders headers, String namespace) {
        String canonical = LogonCommand.canonicalChannel(headers.channel());
        return LogonCommand.of(permEid, headers.channel(), canonical, namespace,
                headers.requestCorrelationId().isBlank() ? UUID.randomUUID().toString() : headers.requestCorrelationId(),
                headers.srcDeviceId());
    }

    public static Map<String, String> normalize(Map<String, String> rawHeaders) {
        Map<String, String> normalized = new LinkedHashMap<>();
        if (rawHeaders != null) {
            rawHeaders.forEach((key, value) -> {
                if (key != null && value != null) {
                    normalized.put(key.toLowerCase(Locale.ROOT), value);
                }
            });
        }
        return normalized;
    }

    private boolean namespaceMatchesGroup(String namespace, String groupMember) {
        return "HASE".equals(groupMember)
                ? "HASE".equals(namespace)
                : "HBAP".equals(namespace) || "AMH".equals(namespace);
    }

    private String first(Map<String, String> headers, String primary, String alias) {
        String value = headers.get(primary.toLowerCase(Locale.ROOT));
        if (value == null || value.isBlank()) {
            value = headers.get(alias.toLowerCase(Locale.ROOT));
        }
        return value;
    }

    private void require(Map<String, String> headers, String value, String headerName) {
        if (value == null || value.isBlank()) {
            throw fail("Missing " + headerName, headerName, "required");
        }
    }

    private ApiValidationException fail(String message, String field, String expected) {
        return new ApiValidationException(message,
                com.hsbc.hbap.obssop.pib.postlogon.api.exception.ChannelErrorCode.REQUEST_PARAM_AMH,
                Map.of("field", field, "expected", expected));
    }
}
