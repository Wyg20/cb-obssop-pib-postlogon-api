package com.hsbc.hbap.obssop.pib.postlogon.api.exception;

import com.hsbc.hbap.obssop.pib.postlogon.api.model.create.FieldError;
import java.util.List;
import org.springframework.http.HttpStatus;

/** Carries HTTP status, stable error code and field/unique-key details for create APIs. */
public class CreateApiException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final HttpStatus status;
    private final String code;
    private final String uniqueKey;
    private final List<FieldError> fieldErrors;

    public CreateApiException(HttpStatus status, String code, String message,
                              String uniqueKey, List<FieldError> fieldErrors) {
        super(message);
        this.status = status;
        this.code = code;
        this.uniqueKey = uniqueKey;
        this.fieldErrors = fieldErrors;
    }

    public static CreateApiException badRequest(List<FieldError> errors) {
        List<FieldError> safeErrors = errors == null ? List.of() : List.copyOf(errors);
        return new CreateApiException(HttpStatus.BAD_REQUEST, "INVALID_REQUEST",
                "Create request validation failed", null, safeErrors);
    }

    public static CreateApiException duplicateKey(String uniqueKey) {
        String key = uniqueKey == null || uniqueKey.isBlank() ? "UNKNOWN_UK" : uniqueKey;
        return new CreateApiException(HttpStatus.CONFLICT, "DUPLICATE_KEY",
                "Unique key violation: " + key, key, null);
    }

    public static CreateApiException unauthorized() {
        return new CreateApiException(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED",
                "Invalid or missing API key", null, null);
    }

    public static CreateApiException writeDisabled() {
        return new CreateApiException(HttpStatus.SERVICE_UNAVAILABLE, "WRITE_API_DISABLED",
                "Write APIs are not enabled on this server (PIB_WRITE_API_KEY is not configured)",
                null, null);
    }

    /** 404 for a missing row or a dictionary code that does not exist. */
    public static CreateApiException notFound(String message) {
        String safeMessage = message == null || message.isBlank() ? "Resource not found" : message;
        return new CreateApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", safeMessage, null, null);
    }

    /** 409 when a DELETE would leave references pointing at a removed parent row. */
    public static CreateApiException referenceConstraint(String refTable) {
        String table = refTable == null || refTable.isBlank() ? "unknown table" : refTable;
        return new CreateApiException(HttpStatus.CONFLICT, "REFERENCE_CONSTRAINT",
                "Row is referenced by " + table, null, null);
    }

    /** 400 with an aggregated field error describing the missing parent reference. */
    public static CreateApiException referenceNotFound(String field, String refTable, Object value) {
        String safeField = field == null || field.isBlank() ? "unknown" : field;
        String table = refTable == null || refTable.isBlank() ? "unknown table" : refTable;
        String rendered = value == null ? "" : String.valueOf(value);
        return new CreateApiException(HttpStatus.BAD_REQUEST, "INVALID_REQUEST",
                "Create request validation failed", null,
                List.of(new FieldError(safeField, "REFERENCE_NOT_FOUND",
                        safeField + " references a missing row in " + table + ": " + rendered)));
    }

    public static CreateApiException internalError() {
        return new CreateApiException(HttpStatus.INTERNAL_SERVER_ERROR, "INTERNAL_ERROR",
                "Unclassified system error", null, null);
    }

    public HttpStatus getStatus() {
        return status;
    }

    public String getCode() {
        return code;
    }

    public String getUniqueKey() {
        return uniqueKey;
    }

    public List<FieldError> getFieldErrors() {
        return fieldErrors;
    }
}
