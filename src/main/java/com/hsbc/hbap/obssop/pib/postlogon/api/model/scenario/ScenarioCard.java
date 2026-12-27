package com.hsbc.hbap.obssop.pib.postlogon.api.model.scenario;

import java.util.List;

/** 201 scenario card: six step results plus ready-to-run logon / Postman / cURL samples. */
public record ScenarioCard(String code, String requestId, String channel, String bankNumber,
                           String nameSpaceName, String permEid, List<StepResult> steps,
                           SampleRequest logonSample, SampleRequest postmanSample,
                           String curlSample) {
}
