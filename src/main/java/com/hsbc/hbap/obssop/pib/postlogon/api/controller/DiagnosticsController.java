package com.hsbc.hbap.obssop.pib.postlogon.api.controller;

import com.hsbc.hbap.obssop.pib.postlogon.api.exception.CreateApiException;
import com.hsbc.hbap.obssop.pib.postlogon.api.model.diagnostics.ErrorCodeDictionary;
import com.hsbc.hbap.obssop.pib.postlogon.api.model.diagnostics.ErrorCodeDictionaryResponse;
import com.hsbc.hbap.obssop.pib.postlogon.api.model.diagnostics.ErrorCodeEntry;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Read-only 22-entry error code dictionary; no API key, no DB access. */
@RestController
public class DiagnosticsController {

    private final ErrorCodeDictionary dictionary;

    public DiagnosticsController(ErrorCodeDictionary dictionary) {
        this.dictionary = dictionary;
    }

    @GetMapping("/api/diagnostics/error-codes")
    public ResponseEntity<ErrorCodeDictionaryResponse> errorCodes(
            @RequestParam(required = false) String code) {
        if (code == null || code.isBlank()) {
            List<ErrorCodeEntry> items = dictionary.all();
            return ResponseEntity.ok(new ErrorCodeDictionaryResponse("OK", items.size(), items));
        }
        List<ErrorCodeEntry> items = dictionary.byCode(code);
        if (items.isEmpty()) {
            throw CreateApiException.notFound("Error code not found: " + code.trim());
        }
        return ResponseEntity.ok(new ErrorCodeDictionaryResponse("OK", items.size(), items));
    }
}
