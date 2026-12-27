package com.hsbc.hbap.obssop.pib.postlogon.api.exception;

import com.hsbc.hbap.obssop.pib.postlogon.api.model.AmhLogonResponse;
import com.hsbc.hbap.obssop.pib.postlogon.api.model.ErrorResponse;
import com.hsbc.hbap.obssop.pib.service.exception.DomainException;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;

/** AMH/HBAP channel-specific exception rendering (inactive 200 for deleted/suspended). */
@Component
public class AmhExceptionHandler {

    private final ChannelErrorMapper errorMapper;

    public AmhExceptionHandler(ChannelErrorMapper errorMapper) {
        this.errorMapper = errorMapper;
    }

    public ResponseEntity<Object> handle(DomainException ex, String requestId, String channel,
                                         String permEid) {
        ChannelErrorCode code = errorMapper.fromDomain(ex.getErrorCode());
        // Only deleted/suspended profiles yield inactive 200; registrationHandler comes from the
        // Profile domain (isRegistrationComplete), never from an HTTP header.
        if (code == ChannelErrorCode.CUSTOMER_DELETED || code == ChannelErrorCode.CUSTOMER_SUSPENDED) {
            AmhLogonResponse inactive = new AmhLogonResponse();
            inactive.setRequestId(requestId);
            inactive.setChannel(channel);
            inactive.setPermEid(permEid);
            inactive.setStatus("inactive");
            inactive.setErrorCode(code.codeForChannel(channel));
            inactive.setBrc(code.brc(code.getInternalCode(), code.getAmhCode()));
            inactive.setWarnings(List.of(code.getInternalCode() + "/" + code.getAmhCode()));
            inactive.setPostRegistrationActionRequiredIndicator("N");
            return ResponseEntity.status(HttpStatus.OK).body(inactive);
        }
        ErrorResponse body = errorMapper.fromDomainException(ex, channel, requestId);
        return ResponseEntity.status(code.statusForChannel(channel)).body(body);
    }
}
