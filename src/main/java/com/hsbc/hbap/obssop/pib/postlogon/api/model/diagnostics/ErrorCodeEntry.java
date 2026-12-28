package com.hsbc.hbap.obssop.pib.postlogon.api.model.diagnostics;

/** One of the 22 addendum 5.1 matrix rows, enriched with reason and repair suggestion. */
public record ErrorCodeEntry(String logicalError, String internalCode, String amhMapping,
                             String haseMapping, Integer amhHttp, Integer haseHttp, String brc,
                             String reason, String suggestion) {
}
