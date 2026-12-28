package com.hsbc.hbap.obssop.pib.postlogon.api.controller;

import com.hsbc.hbap.obssop.pib.postlogon.api.model.scenario.ProvisionRequest;
import com.hsbc.hbap.obssop.pib.postlogon.api.model.scenario.ScenarioCard;
import com.hsbc.hbap.obssop.pib.postlogon.api.service.ScenarioProvisionService;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/** One-call scenario provisioning; an empty body is valid and defaults to HBAP. */
@RestController
public class ScenarioController {

    private final ScenarioProvisionService provisionService;

    public ScenarioController(ScenarioProvisionService provisionService) {
        this.provisionService = provisionService;
    }

    @PostMapping("/api/scenarios/provision")
    public ResponseEntity<ScenarioCard> provision(@RequestBody(required = false) Map<String, Object> body) {
        String channel = body == null ? null : new ProvisionRequest(asString(body.get("channel")))
                .channelOr("HBAP");
        return ResponseEntity.status(HttpStatus.CREATED).body(provisionService.provision(channel));
    }

    private static String asString(Object value) {
        return value == null ? null : String.valueOf(value);
    }
}
