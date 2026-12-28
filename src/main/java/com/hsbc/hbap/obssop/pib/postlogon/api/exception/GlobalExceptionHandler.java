package com.hsbc.hbap.obssop.pib.postlogon.api.exception;

import com.hsbc.hbap.obssop.pib.postlogon.api.config.ApiKeyFilter;
import com.hsbc.hbap.obssop.pib.postlogon.api.model.ErrorResponse;
import com.hsbc.hbap.obssop.pib.postlogon.api.model.create.CreateErrorResponse;
import com.hsbc.hbap.obssop.pib.postlogon.api.model.create.FieldError;
import com.hsbc.hbap.obssop.pib.postlogon.api.model.scenario.ProvisionErrorResponse;
import com.hsbc.hbap.obssop.pib.service.domain.journal.JournalDomainService;
import com.hsbc.hbap.obssop.pib.service.exception.DomainException;
import com.hsbc.hbap.obssop.pib.service.model.BusinessJournal;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.resource.NoResourceFoundException;

/** Central exception handler; computes BRC and isolates request-validation journal writes. */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger LOGGER = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    private final ChannelErrorMapper errorMapper;
    private final AmhExceptionHandler amhExceptionHandler;
    private final HaseExceptionHandler haseExceptionHandler;
    private final ObjectProvider<JournalDomainService> journalProvider;

    public GlobalExceptionHandler(ChannelErrorMapper errorMapper,
                                  AmhExceptionHandler amhExceptionHandler,
                                  HaseExceptionHandler haseExceptionHandler,
                                  ObjectProvider<JournalDomainService> journalProvider) {
        this.errorMapper = errorMapper;
        this.amhExceptionHandler = amhExceptionHandler;
        this.haseExceptionHandler = haseExceptionHandler;
        this.journalProvider = journalProvider;
    }

    @ExceptionHandler(ApiValidationException.class)
    public ResponseEntity<Object> handleValidation(ApiValidationException ex, HttpServletRequest request) {
        String channel = channelOf(request);
        String requestId = requestIdOf(request);
        ChannelErrorCode code = "HASE".equalsIgnoreCase(channel)
                ? ChannelErrorCode.REQUEST_PARAM_HASE : ChannelErrorCode.REQUEST_PARAM_AMH;
        writeRequestValidationJournalIfNeeded(request, requestId, channel, code.getInternalCode());
        ErrorResponse body = errorMapper.toErrorResponse(code, channel, requestId, ex.getMessage(),
                ex.getDetails().isEmpty() ? null : ex.getDetails());
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(body);
    }

    @ExceptionHandler(CreateApiException.class)
    public ResponseEntity<Object> handleCreateApiException(CreateApiException ex, HttpServletRequest request) {
        request.setAttribute("pib.brc", ex.getCode());
        return ResponseEntity.status(ex.getStatus()).body(CreateErrorResponse.from(ex));
    }

    /** Provision failures carry the create-API error shape plus step context; no SQL or stack traces. */
    @ExceptionHandler(ProvisionException.class)
    public ResponseEntity<Object> handleProvisionException(ProvisionException ex,
                                                           HttpServletRequest request) {
        String code = ex.apiCause() == null ? "INTERNAL_ERROR" : ex.apiCause().getCode();
        request.setAttribute("pib.brc", code);
        int status = ex.apiCause() == null
                ? HttpStatus.INTERNAL_SERVER_ERROR.value() : ex.apiCause().getStatus().value();
        return ResponseEntity.status(status).body(ProvisionErrorResponse.from(ex));
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentNotValidException.class})
    public ResponseEntity<Object> handleBadBody(Exception ex, HttpServletRequest request) {
        if (ApiKeyFilter.isWriteApiPath(request)) {
            String code = ex instanceof HttpMessageNotReadableException
                    && ex.getMessage() != null && ex.getMessage().contains("Required request body is missing")
                    ? "REQUIRED" : "INVALID_TYPE";
            String message = "REQUIRED".equals(code)
                    ? "Request body is required" : "Malformed or missing JSON body";
            request.setAttribute("pib.brc", "INVALID_REQUEST");
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(CreateErrorResponse.from(
                    CreateApiException.badRequest(List.of(new FieldError("body", code, message)))));
        }
        String channel = channelOf(request);
        ApiValidationException validation = new ApiValidationException("Malformed or missing JSON body",
                "HASE".equalsIgnoreCase(channel)
                        ? ChannelErrorCode.REQUEST_PARAM_HASE : ChannelErrorCode.REQUEST_PARAM_AMH,
                Map.of("field", "body", "expected", "valid JSON"));
        return handleValidation(validation, request);
    }

    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ResponseEntity<Object> handleUnsupportedMediaType(HttpMediaTypeNotSupportedException ex,
                                                             HttpServletRequest request) {
        if (ApiKeyFilter.isWriteApiPath(request)) {
            request.setAttribute("pib.brc", "INVALID_REQUEST");
            return ResponseEntity.status(HttpStatus.UNSUPPORTED_MEDIA_TYPE)
                    .body(CreateErrorResponse.from(CreateApiException.badRequest(
                            List.of(new FieldError("Content-Type", "INVALID_TYPE",
                                    "Content-Type must be application/json")))));
        }
        return handleUnexpected(ex, request);
    }

    /** Non-numeric id on /api/tables/{table}/{id} is a 400 field error, never a 500. */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<Object> handleTypeMismatch(MethodArgumentTypeMismatchException ex,
                                                     HttpServletRequest request) {
        if (ApiKeyFilter.isWriteApiPath(request)) {
            request.setAttribute("pib.brc", "INVALID_REQUEST");
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(CreateErrorResponse.from(
                    CreateApiException.badRequest(List.of(new FieldError(ex.getName(), "INVALID_TYPE",
                            ex.getName() + " has an invalid type")))));
        }
        return handleUnexpected(ex, request);
    }

    @ExceptionHandler(DomainException.class)
    public ResponseEntity<Object> handleDomain(DomainException ex, HttpServletRequest request) {
        String channel = channelOf(request);
        String requestId = requestIdOf(request);
        String permEid = request.getParameter("permEid");
        if (permEid == null || permEid.isBlank()) {
            permEid = "";
        }
        return "HASE".equalsIgnoreCase(channel)
                ? haseExceptionHandler.handle(ex, requestId, permEid)
                : amhExceptionHandler.handle(ex, requestId, channel, permEid);
    }

    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<Object> handleNotFound(NoResourceFoundException ex, HttpServletRequest request) {
        String path = ex.getResourcePath();
        if (path != null && path.toLowerCase(Locale.ROOT).contains("querynicknamebygroupkey")) {
            ErrorResponse body = errorMapper.toErrorResponse(ChannelErrorCode.ENDPOINT_NOT_FOUND,
                    channelOf(request), requestIdOf(request),
                    "Nickname endpoint requires ikp-sct profile", null);
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(body);
        }
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(errorMapper.toErrorResponse(
                ChannelErrorCode.ENDPOINT_NOT_FOUND, channelOf(request), requestIdOf(request),
                "Resource not found", null));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Object> handleUnexpected(Exception ex, HttpServletRequest request) {
        if (ApiKeyFilter.isWriteApiPath(request)) {
            LOGGER.error("PIB_UNCLASSIFIED_EXCEPTION path={} type={}",
                    request.getRequestURI(), ex.getClass().getSimpleName());
            request.setAttribute("pib.brc", "INTERNAL_ERROR");
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(CreateErrorResponse.from(CreateApiException.internalError()));
        }
        LOGGER.error("PIB_UNCLASSIFIED_EXCEPTION path={} message={}",
                request.getRequestURI(), ex.getMessage());
        String channel = channelOf(request);
        ChannelErrorCode code = ChannelErrorCode.INTERNAL_ERROR;
        ErrorResponse body = errorMapper.toErrorResponse(code, channel, requestIdOf(request),
                "Unclassified system error", null);
        return ResponseEntity.status(code.statusForChannel(channel)).body(body);
    }

    private String channelOf(HttpServletRequest request) {
        String group = request.getHeader("X-HSBC-Chnl-Group-Member");
        if (group == null || group.isBlank()) {
            group = request.getHeader("X-Channel");
        }
        if (group == null || group.isBlank()) {
            return "HBAP";
        }
        String normalized = group.trim().toUpperCase(Locale.ROOT);
        return "HASE".equals(normalized) ? "HASE" : "HBAP";
    }

    private String requestIdOf(HttpServletRequest request) {
        String id = request.getHeader("X-HSBC-Request-Correlation-Id");
        if (id == null || id.isBlank()) {
            id = request.getHeader("Request-Correlation-Id");
        }
        return id == null || id.isBlank() ? UUID.randomUUID().toString() : id;
    }

    /** Request parsing/assembly validation failures do not write business journals. */
    private void writeRequestValidationJournalIfNeeded(HttpServletRequest request, String requestId,
                                                      String channel, String errorCode) {
        if (journalProvider.getIfAvailable() == null) {
            return;
        }
        String path = request.getRequestURI() == null ? "" : request.getRequestURI();
        if (!path.contains("customer-logon")) {
            return;
        }
        LOGGER.debug("PIB_REQUEST_VALIDATION_NO_JOURNAL requestId={} channel={} errorCode={}",
                requestId, channel, errorCode);
    }
}
