package com.hsbc.hbap.obssop.pib.postlogon.api.model;

/**
 * Normalized HSBC channel headers. Canonical header names use X-HSBC-* per the addendum;
 * unprefixed Excel aliases are accepted for compatibility.
 */
public record LogonChannelHeaders(
        String groupMember,
        String channel,
        String namespaceName,
        String requestCorrelationId,
        String sessionCorrelationId,
        String srcDeviceId,
        String consumerId,
        String channelId,
        String countryCode
) {

    public static final String H_GROUP_MEMBER = "X-HSBC-Chnl-Group-Member";
    public static final String H_CHANNEL = "X-HSBC-Channel-Id";
    public static final String H_NAMESPACE = "X-HSBC-NameSpace-Name";
    public static final String H_REQUEST_CORRELATION_ID = "X-HSBC-Request-Correlation-Id";
    public static final String H_SESSION_CORRELATION_ID = "X-HSBC-Session-Correlation-Id";
    public static final String H_SOURCE_SYSTEM_ID = "X-HSBC-Source-System-Id";
    public static final String H_SAM_I3 = "X-HSBC-SamI3";
    public static final String H_SRC_USER_AGENT = "X-HSBC-Src-User-Agent";
    public static final String H_SRC_DEVICE_ID = "X-HSBC-Src-Device-Id";
    public static final String H_COUNTRY_CODE = "X-HSBC-Chnl-Country-Code";
    public static final String H_LOCALE = "X-HSBC-Locale";
    public static final String H_CONSUMER_ID = "X-HSBC-Consumer-Id";
    public static final String H_GLOBAL_CHANNEL_ID = "X-HSBC-Global-Channel-Id";
    public static final String H_TARGET_ENV = "X-HSBC-Target-System-Environment-Id";

    public static final String LEGACY_GROUP_MEMBER = "X-Channel";

    public LogonChannelHeaders {
        groupMember = emptyIfNull(groupMember);
        channel = emptyIfNull(channel);
        namespaceName = emptyIfNull(namespaceName);
        requestCorrelationId = emptyIfNull(requestCorrelationId);
        sessionCorrelationId = emptyIfNull(sessionCorrelationId);
        srcDeviceId = emptyIfNull(srcDeviceId);
        consumerId = emptyIfNull(consumerId);
        channelId = emptyIfNull(channelId);
        countryCode = emptyIfNull(countryCode);
    }

    private static String emptyIfNull(String value) {
        return value == null ? "" : value;
    }
}
