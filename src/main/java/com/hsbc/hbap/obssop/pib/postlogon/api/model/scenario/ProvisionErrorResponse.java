package com.hsbc.hbap.obssop.pib.postlogon.api.model.scenario;

import com.hsbc.hbap.obssop.pib.postlogon.api.exception.ProvisionException;
import com.hsbc.hbap.obssop.pib.postlogon.api.model.create.FieldError;
import java.util.List;

/**
 * Failure body for {@code POST /api/scenarios/provision}: the create-API error shape
 * extended with the request id, the failed step number and the steps already completed.
 */
public record ProvisionErrorResponse(String code, String message, String uniqueKey,
                                     List<FieldError> fieldErrors, List<FieldError> errors,
                                     String requestId, int failedStep,
                                     List<StepResult> completedSteps) {

    /** Builds the failure body, sharing one field-error instance between both aliases. */
    public static ProvisionErrorResponse from(ProvisionException ex) {
        List<FieldError> errors = ex.apiCause() == null ? null : ex.apiCause().getFieldErrors();
        String code = ex.apiCause() == null ? "INTERNAL_ERROR" : ex.apiCause().getCode();
        String message = ex.apiCause() == null ? "Unclassified system error" : ex.apiCause().getMessage();
        String uniqueKey = ex.apiCause() == null ? null : ex.apiCause().getUniqueKey();
        return new ProvisionErrorResponse(code, message, uniqueKey, errors, errors,
                ex.getRequestId(), ex.getFailedStep(), ex.getCompletedSteps());
    }
}
