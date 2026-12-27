package com.hsbc.hbap.obssop.pib.postlogon.api.controller;

import com.hsbc.hbap.obssop.pib.postlogon.api.model.NicknameQueryRequest;
import com.hsbc.hbap.obssop.pib.postlogon.api.model.NicknameQueryResponse;
import com.hsbc.hbap.obssop.pib.postlogon.api.service.NicknameQueryAppService;
import jakarta.servlet.http.HttpServletRequest;
import java.util.UUID;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Registered only under the ikp-sct profile. */
@Profile("ikp-sct")
@RestController
@RequestMapping("/api/nicknames")
public class NicknameController {

    private final NicknameQueryAppService queryAppService;

    public NicknameController(NicknameQueryAppService queryAppService) {
        this.queryAppService = queryAppService;
    }

    @PostMapping("/queryNicknameByGroupKey")
    public NicknameQueryResponse queryNicknameByGroupKey(
            @RequestBody(required = false) NicknameQueryRequest request,
            HttpServletRequest servletRequest) {
        String correlationId = servletRequest.getHeader("X-HSBC-Request-Correlation-Id");
        String requestId = correlationId == null || correlationId.isBlank()
                ? UUID.randomUUID().toString() : correlationId;
        return queryAppService.queryByGroupKey(request == null ? "" : request.getGroupKey(), requestId);
    }
}
