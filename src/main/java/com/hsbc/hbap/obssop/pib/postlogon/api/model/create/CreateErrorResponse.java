package com.hsbc.hbap.obssop.pib.postlogon.api.model.create;

import com.hsbc.hbap.obssop.pib.postlogon.api.exception.CreateApiException;
import java.util.List;

/** Unified error body for 400/401/409/503/500 create-API responses. */
public record CreateErrorResponse(String code, String message, String uniqueKey,
                                  List<FieldError> fieldErrors, List<FieldError> errors) {

    /** Builds the response from a {@link CreateApiException}, sharing one field-error list. */
    public static CreateErrorResponse from(CreateApiException ex) {
        List<FieldError> errors = ex.getFieldErrors();
        return new CreateErrorResponse(ex.getCode(), ex.getMessage(), ex.getUniqueKey(), errors, errors);
    }
}
