package com.hsbc.hbap.obssop.pib.postlogon.api.model.diagnostics;

import java.util.List;

/** Read-only dictionary response; total always equals items.size(). */
public record ErrorCodeDictionaryResponse(String code, int total, List<ErrorCodeEntry> items) {
}
