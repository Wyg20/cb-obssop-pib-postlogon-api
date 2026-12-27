package com.hsbc.hbap.obssop.pib.postlogon.api.controller;

import com.hsbc.hbap.obssop.pib.postlogon.api.assembler.LogonRequestAssembler;
import com.hsbc.hbap.obssop.pib.postlogon.api.model.LogonRequest;
import com.hsbc.hbap.obssop.pib.postlogon.api.service.LogonAppService;
import com.hsbc.hbap.obssop.pib.service.model.LogonCommand;
import jakarta.servlet.http.HttpServletRequest;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Single HTTP entry point for the post-logon flow. */
@RestController
@RequestMapping("/v1")
public class LogonController {

    private final LogonRequestAssembler assembler;
    private final LogonAppService logonAppService;

    public LogonController(LogonRequestAssembler assembler, LogonAppService logonAppService) {
        this.assembler = assembler;
        this.logonAppService = logonAppService;
    }

    @PostMapping("/customer-logon")
    public ResponseEntity<Object> customerLogon(
            @RequestHeader Map<String, String> headers,
            @RequestBody(required = false) LogonRequest body,
            HttpServletRequest servletRequest) {
        Map<String, String> combinedHeaders = new LinkedHashMap<>(headers);
        String correlationId = servletRequest.getHeader("X-HSBC-Request-Correlation-Id");
        if (correlationId == null || correlationId.isBlank()) {
            correlationId = servletRequest.getHeader("Request-Correlation-Id");
        }
        if (correlationId != null && !correlationId.isBlank()) {
            combinedHeaders.put("x-hsbc-request-correlation-id", correlationId);
        }
        LogonCommand command = assembler.assembleRequest(combinedHeaders, body);
        return logonAppService.logon(command);
    }
}
