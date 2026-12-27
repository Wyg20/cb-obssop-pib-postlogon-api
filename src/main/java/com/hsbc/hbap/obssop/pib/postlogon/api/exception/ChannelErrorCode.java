package com.hsbc.hbap.obssop.pib.postlogon.api.exception;

import org.springframework.http.HttpStatus;

/**
 * Single source of truth for the 22-entry channel error matrix.
 * Holds internal PBE code, BRC suffix and channel-specific HTTP status/mapping.
 */
public enum ChannelErrorCode {
    CUSTOMER_NOT_FOUND("PBE5028", "003", "003", HttpStatus.NOT_FOUND, HttpStatus.NOT_FOUND,
            "Customer profile not found"),
    INVALID_DATA("PBE5130", "463", "8L0", HttpStatus.BAD_REQUEST, HttpStatus.INTERNAL_SERVER_ERROR,
            "Invalid business data"),
    DATABASE_ERROR("PBE5813", "0B6", "8L1", HttpStatus.INTERNAL_SERVER_ERROR, HttpStatus.INTERNAL_SERVER_ERROR,
            "Database access error"),
    CUSTOMER_DELETED("PBE5884", "300", "300", HttpStatus.OK, HttpStatus.CREATED,
            "Customer profile is deleted"),
    CUSTOMER_SUSPENDED("PBE5809", "300", "300", HttpStatus.OK, HttpStatus.CREATED,
            "Customer profile is suspended"),
    CUSTOMER_ACCOUNT_ERROR("PBE5811", "839", "8L4", HttpStatus.NOT_FOUND, HttpStatus.NOT_FOUND,
            "No applicable customer account"),
    REQUEST_PARAM_AMH("HBAP_RQ400", "", "", HttpStatus.BAD_REQUEST, HttpStatus.BAD_REQUEST,
            "Invalid request parameters"),
    REQUEST_PARAM_HASE("HASE_CBI400", "", "", HttpStatus.BAD_REQUEST, HttpStatus.BAD_REQUEST,
            "Invalid request parameters"),
    INTERNAL_ERROR("GENERAL_UNCLASSIFIED_EXCEPTION", "HBAP-INTERNAL-ERROR", "HASE-INTERNAL-ERROR",
            HttpStatus.INTERNAL_SERVER_ERROR, HttpStatus.INTERNAL_SERVER_ERROR, "Unclassified system error"),
    ENDPOINT_NOT_FOUND("NICKNAME-ENDPOINT-NOT-FOUND", "", "", HttpStatus.NOT_FOUND, HttpStatus.NOT_FOUND,
            "Nickname endpoint is not enabled");

    private final String internalCode;
    private final String amhCode;
    private final String haseCode;
    private final HttpStatus amhStatus;
    private final HttpStatus haseStatus;
    private final String defaultMessage;

    ChannelErrorCode(String internalCode, String amhCode, String haseCode,
                     HttpStatus amhStatus, HttpStatus haseStatus, String defaultMessage) {
        this.internalCode = internalCode;
        this.amhCode = amhCode;
        this.haseCode = haseCode;
        this.amhStatus = amhStatus;
        this.haseStatus = haseStatus;
        this.defaultMessage = defaultMessage;
    }

    public String getInternalCode() {
        return internalCode;
    }

    public String getAmhCode() {
        return amhCode;
    }

    public String getHaseCode() {
        return haseCode;
    }

    public HttpStatus getAmhStatus() {
        return amhStatus;
    }

    public HttpStatus getHaseStatus() {
        return haseStatus;
    }

    public String getDefaultMessage() {
        return defaultMessage;
    }

    public boolean isHaseChannel(String channel) {
        return "HASE".equalsIgnoreCase(channel == null ? "" : channel.trim());
    }

    /**
     * Error code used in the response body and journal. The channel-specific
     * amhCode/haseCode values are message IDs contributing to the 9-character BRC,
     * not replacement error codes.
     */
    public String codeForChannel(String channel) {
        return internalCode;
    }

    public HttpStatus statusForChannel(String channel) {
        return isHaseChannel(channel) ? haseStatus : amhStatus;
    }

    /** BRC = first 9 non-whitespace characters of (errorCode + messageID). */
    public String brc(String errorCode, String messageId) {
        String combined = (errorCode == null ? "" : errorCode) + (messageId == null ? "" : messageId);
        String cleaned = combined.replaceAll("\\s+", "");
        return cleaned.substring(0, Math.min(9, cleaned.length()));
    }
}
