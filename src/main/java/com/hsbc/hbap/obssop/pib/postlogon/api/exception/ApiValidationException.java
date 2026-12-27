package com.hsbc.hbap.obssop.pib.postlogon.api.exception;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/** Raised by the 6-step request validation chain; short-circuits before domain logic. */
public class ApiValidationException extends RuntimeException {

    private final ChannelErrorCode channelErrorCode;
    private final Map<String, Object> details;

    public ApiValidationException(String message) {
        this(message, ChannelErrorCode.REQUEST_PARAM_AMH, Collections.emptyMap());
    }

    public ApiValidationException(String message, ChannelErrorCode channelErrorCode,
                                  Map<String, Object> details) {
        super(message);
        this.channelErrorCode = channelErrorCode == null ? ChannelErrorCode.REQUEST_PARAM_AMH : channelErrorCode;
        this.details = details == null
                ? Collections.emptyMap()
                : Collections.unmodifiableMap(new LinkedHashMap<>(details));
    }

    public ChannelErrorCode getChannelErrorCode() {
        return channelErrorCode;
    }

    public Map<String, Object> getDetails() {
        return details;
    }
}
