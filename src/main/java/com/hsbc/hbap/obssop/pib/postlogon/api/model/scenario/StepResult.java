package com.hsbc.hbap.obssop.pib.postlogon.api.model.scenario;

/** Outcome of one orchestration step in a scenario card. */
public record StepResult(int step, String table, String path, long id, String code, boolean success) {
}
