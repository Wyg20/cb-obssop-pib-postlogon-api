package com.hsbc.hbap.obssop.pib.postlogon.api.exception;

import com.hsbc.hbap.obssop.pib.postlogon.api.model.ErrorResponse;
import com.hsbc.hbap.obssop.pib.postlogon.api.model.HaseLogonResponse;
import com.hsbc.hbap.obssop.pib.service.exception.DomainException;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;

/** HASE channel-specific exception rendering (warning 201 for deleted/suspended). */
@Component
public class HaseExceptionHandler {

    private final ChannelErrorMapper errorMapper;

    public HaseExceptionHandler(ChannelErrorMapper errorMapper) {
        this.errorMapper = errorMapper;
    }

    public ResponseEntity<Object> handle(DomainException ex, String requestId, String permEid) {
        ChannelErrorCode code = errorMapper.fromDomain(ex.getErrorCode());
        if (code == ChannelErrorCode.CUSTOMER_DELETED || code == ChannelErrorCode.CUSTOMER_SUSPENDED) {
            HaseLogonResponse warning = new HaseLogonResponse();
            warning.setRequestId(requestId);
            warning.setChannel("HASE");
            warning.setPermEid(permEid);
            warning.setStatus("warning");
            warning.setErrorCode(code.codeForChannel("HASE"));
            warning.setBrc(code.brc(code.getInternalCode(), code.getHaseCode()));
            warning.setWarnings(List.of(code.getInternalCode() + "/" + code.getHaseCode()));
            return ResponseEntity.status(code.statusForChannel("HASE")).body(warning);
        }
        ErrorResponse body = errorMapper.fromDomainException(ex, "HASE", requestId);
        return ResponseEntity.status(code.statusForChannel("HASE")).body(body);
    }
}
