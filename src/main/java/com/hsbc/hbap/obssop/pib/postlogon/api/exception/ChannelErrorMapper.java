package com.hsbc.hbap.obssop.pib.postlogon.api.exception;

import com.hsbc.hbap.obssop.pib.postlogon.api.model.ErrorResponse;
import com.hsbc.hbap.obssop.pib.service.exception.DomainException;
import com.hsbc.hbap.obssop.pib.service.exception.ErrorCode;
import java.util.Map;
import org.springframework.stereotype.Component;

/** Maps domain/api errors to the single channel error dictionary and 9-character BRC. */
@Component
public class ChannelErrorMapper {

    public ChannelErrorCode fromDomain(ErrorCode errorCode) {
        if (errorCode == null) {
            return ChannelErrorCode.INTERNAL_ERROR;
        }
        return switch (errorCode) {
            case CUSTOMER_NOT_FOUND -> ChannelErrorCode.CUSTOMER_NOT_FOUND;
            case CUSTOMER_DELETED -> ChannelErrorCode.CUSTOMER_DELETED;
            case CUSTOMER_SUSPENDED -> ChannelErrorCode.CUSTOMER_SUSPENDED;
            case CUSTOMER_ACCOUNT_ERROR -> ChannelErrorCode.CUSTOMER_ACCOUNT_ERROR;
            case INVALID_DATA, INVALID_GROUP_KEY, BAD_REQUEST,
                    INVALID_CHANNEL, INVALID_NAMESPACE, INVALID_PERM_EID -> ChannelErrorCode.INVALID_DATA;
            case DATABASE_ERROR, GENERAL_UNCLASSIFIED_EXCEPTION, INTERNAL_ERROR -> ChannelErrorCode.DATABASE_ERROR;
            default -> ChannelErrorCode.INTERNAL_ERROR;
        };
    }

    public ErrorResponse toErrorResponse(ChannelErrorCode code, String channel, String requestId,
                                         String message, Map<String, Object> details) {
        String mappedCode = code.codeForChannel(channel);
        String brc = code.brc(mappedCode,
                code.isHaseChannel(channel) ? code.getHaseCode() : code.getAmhCode());
        return new ErrorResponse(requestId, mappedCode, brc,
                message == null || message.isBlank() ? code.getDefaultMessage() : message,
                channel, null, details == null || details.isEmpty() ? null : details);
    }

    public ErrorResponse fromDomainException(DomainException ex, String channel, String requestId) {
        ChannelErrorCode code = fromDomain(ex.getErrorCode());
        String mappedCode = code.codeForChannel(channel);
        String brc = code.brc(code.getInternalCode(), code.isHaseChannel(channel) ? code.getHaseCode() : code.getAmhCode());
        return new ErrorResponse(requestId, mappedCode, brc, ex.getMessage(),
                channel, code == ChannelErrorCode.CUSTOMER_DELETED || code == ChannelErrorCode.CUSTOMER_SUSPENDED
                        ? (code.isHaseChannel(channel) ? "warning" : "inactive") : null,
                ex.getDetails().isEmpty() ? null : ex.getDetails());
    }

    public ErrorResponse forValidation(String channel, String requestId, String message,
                                       Map<String, Object> details) {
        ChannelErrorCode code = "HASE".equalsIgnoreCase(channel == null ? "" : channel)
                ? ChannelErrorCode.REQUEST_PARAM_HASE
                : ChannelErrorCode.REQUEST_PARAM_AMH;
        return toErrorResponse(code, channel, requestId, message, details);
    }
}
