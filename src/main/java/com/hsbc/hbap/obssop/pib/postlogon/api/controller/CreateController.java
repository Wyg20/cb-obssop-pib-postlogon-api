package com.hsbc.hbap.obssop.pib.postlogon.api.controller;

import com.hsbc.hbap.obssop.pib.postlogon.api.model.create.CreateResponse;
import com.hsbc.hbap.obssop.pib.postlogon.api.model.create.CreateTableSpec;
import com.hsbc.hbap.obssop.pib.postlogon.api.service.CreateAppService;
import com.hsbc.hbap.obssop.pib.postlogon.api.validator.CreateRequestValidator;
import com.hsbc.hbap.obssop.pib.postlogon.api.validator.ReferenceIntegrityChecker;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Six create endpoints mapping 1:1 to the writable PIB tables. */
@RestController
@RequestMapping("/api/create")
public class CreateController {

    private final CreateRequestValidator validator;
    private final CreateAppService createAppService;
    private final ReferenceIntegrityChecker referenceIntegrityChecker;

    public CreateController(CreateRequestValidator validator, CreateAppService createAppService,
                            ReferenceIntegrityChecker referenceIntegrityChecker) {
        this.validator = validator;
        this.createAppService = createAppService;
        this.referenceIntegrityChecker = referenceIntegrityChecker;
    }

    @PostMapping(value = "/channel-bank-mapping", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<CreateResponse> createChannelBankMapping(
            @RequestBody(required = false) Map<String, Object> body) {
        return execute(CreateTableSpec.CHANNEL_BANK_MAPPING, body);
    }

    @PostMapping(value = "/customer-profile", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<CreateResponse> createCustomerProfile(
            @RequestBody(required = false) Map<String, Object> body) {
        return execute(CreateTableSpec.CUSTOMER_PROFILE, body);
    }

    @PostMapping(value = "/account", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<CreateResponse> createAccount(
            @RequestBody(required = false) Map<String, Object> body) {
        return execute(CreateTableSpec.ACCOUNT, body);
    }

    @PostMapping(value = "/account-package", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<CreateResponse> createAccountPackage(
            @RequestBody(required = false) Map<String, Object> body) {
        return execute(CreateTableSpec.ACCOUNT_PACKAGE, body);
    }

    @PostMapping(value = "/nickname-rule", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<CreateResponse> createNicknameRule(
            @RequestBody(required = false) Map<String, Object> body) {
        return execute(CreateTableSpec.NICKNAME_RULE, body);
    }

    @PostMapping(value = "/business-journal", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<CreateResponse> createBusinessJournal(
            @RequestBody(required = false) Map<String, Object> body) {
        return execute(CreateTableSpec.BUSINESS_JOURNAL, body);
    }

    private ResponseEntity<CreateResponse> execute(CreateTableSpec spec, Map<String, Object> body) {
        Map<String, Object> validated = validator.validate(spec, body);
        referenceIntegrityChecker.validate(spec, validated);
        return ResponseEntity.status(HttpStatus.CREATED).body(createAppService.create(spec, validated));
    }
}
