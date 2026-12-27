package com.hsbc.hbap.obssop.pib.postlogon.api.model.create;

/** One field-level validation error for create API responses. */
public record FieldError(String field, String code, String message) {

    public FieldError {
        field = field == null ? "" : field;
        code = code == null ? "INVALID_REQUEST" : code;
        message = message == null ? "" : message;
    }
}
