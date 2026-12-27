package com.hsbc.hbap.obssop.pib.postlogon.api.exception;

import com.hsbc.hbap.obssop.pib.postlogon.api.model.scenario.StepResult;
import java.util.List;

/**
 * Wraps a step failure of the six-step scenario orchestrator. Carries the machine-readable
 * {@link CreateApiException} cause plus the step context needed by the failure response;
 * the surrounding {@code @Transactional(REQUIRED)} boundary rolls back all six inserts.
 */
public class ProvisionException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final CreateApiException cause;
    private final String requestId;
    private final int failedStep;
    private final List<StepResult> completedSteps;

    public ProvisionException(CreateApiException cause, String requestId, int failedStep,
                              List<StepResult> completedSteps) {
        super(cause == null ? "Provisioning failed" : cause.getMessage(), cause);
        this.cause = cause;
        this.requestId = requestId;
        this.failedStep = failedStep;
        this.completedSteps = completedSteps == null ? List.of() : List.copyOf(completedSteps);
    }

    @Override
    public synchronized CreateApiException getCause() {
        return cause;
    }

    public CreateApiException apiCause() {
        return cause;
    }

    public String getRequestId() {
        return requestId;
    }

    public int getFailedStep() {
        return failedStep;
    }

    public List<StepResult> getCompletedSteps() {
        return completedSteps;
    }
}
