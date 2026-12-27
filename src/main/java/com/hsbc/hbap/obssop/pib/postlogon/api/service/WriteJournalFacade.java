package com.hsbc.hbap.obssop.pib.postlogon.api.service;

import com.hsbc.hbap.obssop.pib.service.domain.journal.JournalDomainService;
import com.hsbc.hbap.obssop.pib.service.model.BusinessJournal;
import com.hsbc.hbap.obssop.pib.service.model.LogonCommand;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/** Builds the ~119 character ULGN journal message and delegates asynchronous persistence. */
@Component
public class WriteJournalFacade {

    private static final Logger LOGGER = LoggerFactory.getLogger(WriteJournalFacade.class);
    private static final DateTimeFormatter JOURNAL_TIME = DateTimeFormatter
            .ofPattern("yyyy-MM-dd HH:mm:ss").withZone(ZoneId.of("Asia/Shanghai"));

    private final JournalDomainService journalDomainService;

    public WriteJournalFacade(JournalDomainService journalDomainService) {
        this.journalDomainService = journalDomainService;
    }

    public void writeJournal(LogonCommand command, String resultStatus, String errorCode, long durationMs) {
        BusinessJournal journal = new BusinessJournal();
        journal.setRequestId(command.requestId());
        journal.setPermEid(command.permEid());
        journal.setChannel(command.channel());
        journal.setEventType("SUCCESS".equals(resultStatus) ? "LOGON_SUCCESS" : "LOGON_FAILURE");
        journal.setResultStatus(resultStatus);
        journal.setErrorCode(errorCode == null || errorCode.isBlank()
                ? "GENERAL_UNCLASSIFIED_EXCEPTION" : errorCode);
        journal.setMessageBody(buildMessageBody(command.bankNumber(), command.permEid(),
                journal.getErrorCode(), command.srcDeviceId()));
        journal.setDurationMs(durationMs);
        journal.setCreatedAt(LocalDateTime.now(ZoneId.of("Asia/Shanghai")));
        journalDomainService.writeJournal(journal);
    }

    /** bankNo(3)+ULGN(4)+N(1)+permNetId(30)+retChanged(15)+srcDeviceId(40)+UUID(7)+1+timestamp(19) = 120 chars. */
    public String buildMessageBody(String bankNumber, String permNetId,
                                   String resultCode, String srcDeviceId) {
        String bankNo = bankNumber == null ? "000" : bankNumber.trim();
        if (bankNo.length() < 3) {
            bankNo = ("000" + bankNo).substring(bankNo.length());
        } else {
            bankNo = bankNo.substring(0, 3);
        }
        String uuid7 = UUID.randomUUID().toString().replace("-", "").substring(0, 7).toUpperCase(Locale.ROOT);
        String now = JOURNAL_TIME.format(java.time.Instant.now());
        return bankNo
                + "ULGN"
                + "N"
                + padRight(permNetId, 30)
                + padRight(resultCode, 15)
                + padRight(srcDeviceId, 40)
                + uuid7
                + "1"
                + now;
    }

    private String padRight(String value, int length) {
        String safe = value == null ? "" : value;
        return safe.length() >= length ? safe.substring(0, length) : safe + " ".repeat(length - safe.length());
    }

    /** Failure isolation helper used by LogonAppServiceImpl.logJournalSafely. */
    public void writeJournalSafely(LogonCommand command, String resultStatus,
                                   String errorCode, long durationMs) {
        try {
            writeJournal(command, resultStatus, errorCode, durationMs);
        } catch (RuntimeException ex) {
            LOGGER.warn("JOURNAL FACADE ISOLATED requestId={} message={}",
                    command.requestId(), ex.getMessage());
        }
    }
}
