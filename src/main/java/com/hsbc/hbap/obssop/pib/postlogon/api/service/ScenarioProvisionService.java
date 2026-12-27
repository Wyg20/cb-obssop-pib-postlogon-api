package com.hsbc.hbap.obssop.pib.postlogon.api.service;

import com.hsbc.hbap.obssop.pib.postlogon.api.model.scenario.ScenarioCard;

/** One-call provisioning of a directly logon-able business chain. */
public interface ScenarioProvisionService {

    ScenarioCard provision(String channel);
}
