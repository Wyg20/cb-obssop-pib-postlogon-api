package com.hsbc.hbap.obssop.pib.postlogon.api.service.impl;

import com.hsbc.hbap.obssop.pib.postlogon.api.exception.CreateApiException;
import com.hsbc.hbap.obssop.pib.postlogon.api.exception.ProvisionException;
import com.hsbc.hbap.obssop.pib.postlogon.api.infrastructure.dao.CreateRecordDao;
import com.hsbc.hbap.obssop.pib.postlogon.api.model.create.CreateResponse;
import com.hsbc.hbap.obssop.pib.postlogon.api.model.create.CreateTableSpec;
import com.hsbc.hbap.obssop.pib.postlogon.api.model.scenario.ProvisionStep;
import com.hsbc.hbap.obssop.pib.postlogon.api.model.scenario.ScenarioCard;
import com.hsbc.hbap.obssop.pib.postlogon.api.model.scenario.StepResult;
import com.hsbc.hbap.obssop.pib.postlogon.api.service.CreateAppService;
import com.hsbc.hbap.obssop.pib.postlogon.api.service.ScenarioPlanFactory;
import com.hsbc.hbap.obssop.pib.postlogon.api.service.ScenarioProvisionService;
import com.hsbc.hbap.obssop.pib.postlogon.api.validator.CreateRequestValidator;
import com.hsbc.hbap.obssop.pib.postlogon.api.validator.ReferenceIntegrityChecker;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Executes the six strictly ordered create steps inside one {@code REQUIRED} transaction.
 * Any {@link CreateApiException} is wrapped in {@link ProvisionException}, which rolls the
 * whole chain back and reports the failed step plus the completed steps.
 */
@Service
public class ScenarioProvisionServiceImpl implements ScenarioProvisionService {

    private final CreateRequestValidator validator;
    private final CreateAppService createAppService;
    private final CreateRecordDao createRecordDao;
    private final ScenarioPlanFactory planFactory;
    private final ReferenceIntegrityChecker referenceChecker;

    public ScenarioProvisionServiceImpl(CreateRequestValidator validator,
                                        CreateAppService createAppService,
                                        CreateRecordDao createRecordDao,
                                        ScenarioPlanFactory planFactory,
                                        ReferenceIntegrityChecker referenceChecker) {
        this.validator = validator;
        this.createAppService = createAppService;
        this.createRecordDao = createRecordDao;
        this.planFactory = planFactory;
        this.referenceChecker = referenceChecker;
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRED)
    public ScenarioCard provision(String channel) {
        String requestId = planFactory.newRequestId();
        String suffix = planFactory.newUniqueSuffix();
        String canonical;
        try {
            canonical = planFactory.normalizeChannel(channel);
        } catch (CreateApiException ex) {
            throw new ProvisionException(ex, requestId, 0, List.of());
        }
        String bankNumber = planFactory.bankNumberOf(canonical);
        String namespace = planFactory.namespaceOf(canonical);
        String permEid = planFactory.permEidOf(suffix);
        List<Map<String, Object>> payloads = planFactory.payloads(canonical, requestId, suffix);
        List<Map<String, Object>> accounts = planFactory.accountPayloads(canonical, suffix);
        List<StepResult> results = new ArrayList<>();

        for (ProvisionStep step : ProvisionStep.values()) {
            try {
                if (step == ProvisionStep.CHANNEL_BANK_MAPPING) {
                    results.add(ensureMapping(step, canonical, namespace, bankNumber,
                            payloads.get(step.step() - 1)));
                } else if (step == ProvisionStep.ACCOUNT) {
                    long firstId = 0L;
                    for (Map<String, Object> payload : accounts) {
                        CreateResponse created = createValidated(step.spec(), payload);
                        if (firstId == 0L) {
                            firstId = created.id();
                        }
                    }
                    results.add(success(step, firstId, "CREATED"));
                } else {
                    CreateResponse created = createValidated(step.spec(), payloads.get(step.step() - 1));
                    results.add(success(step, created.id(), "CREATED"));
                }
            } catch (CreateApiException ex) {
                throw new ProvisionException(ex, requestId, step.step(), List.copyOf(results));
            }
        }
        return new ScenarioCard("PROVISIONED", requestId, canonical, bankNumber, namespace, permEid,
                List.copyOf(results), planFactory.logonSample(canonical, permEid),
                planFactory.postmanSample(canonical, permEid), planFactory.curlSample(canonical, permEid));
    }

    /**
     * Step 1 is idempotent: the seed already occupies uk_channel_namespace(channel,
     * namespace_name), so an unconditional INSERT would produce 409 on the second call.
     */
    private StepResult ensureMapping(ProvisionStep step, String channel, String namespace,
                                     String bankNumber, Map<String, Object> payload) {
        Map<String, Object> existing = createRecordDao.findByChannelNamespace(channel, namespace);
        if (existing == null) {
            CreateResponse created = createValidated(step.spec(), payload);
            return success(step, created.id(), "CREATED");
        }
        long id = ((Number) existing.get("id")).longValue();
        String currentBank = String.valueOf(existing.get("bank_number"));
        String currentEnabled = String.valueOf(existing.get("enabled"));
        if (!bankNumber.equals(currentBank) || !"Y".equalsIgnoreCase(currentEnabled)) {
            createRecordDao.correctMapping(id, bankNumber, "Y");
            return success(step, id, "CORRECTED");
        }
        return success(step, id, "REUSED");
    }

    private CreateResponse createValidated(CreateTableSpec spec, Map<String, Object> payload) {
        Map<String, Object> validated = validator.validate(spec, payload);
        referenceChecker.validate(spec, validated);
        return createAppService.create(spec, validated);
    }

    private static StepResult success(ProvisionStep step, long id, String code) {
        return new StepResult(step.step(), step.table(), step.path(), id, code, true);
    }
}
