package com.hsbc.hbap.obssop.pib.postlogon.api.service.impl;

import com.hsbc.hbap.obssop.pib.postlogon.api.assembler.AccountAssembler;
import com.hsbc.hbap.obssop.pib.postlogon.api.encoding.DemoFieldEncoder;
import com.hsbc.hbap.obssop.pib.postlogon.api.exception.ChannelErrorMapper;
import com.hsbc.hbap.obssop.pib.postlogon.api.factory.AmhLogonResponseFactory;
import com.hsbc.hbap.obssop.pib.postlogon.api.factory.HaseLogonResponseFactory;
import com.hsbc.hbap.obssop.pib.postlogon.api.model.AccountResponseDTO;
import com.hsbc.hbap.obssop.pib.postlogon.api.model.AmhLogonResponse;
import com.hsbc.hbap.obssop.pib.postlogon.api.model.HaseLogonResponse;
import com.hsbc.hbap.obssop.pib.postlogon.api.service.LogonAppService;
import com.hsbc.hbap.obssop.pib.postlogon.api.service.WriteJournalFacade;
import com.hsbc.hbap.obssop.pib.service.diagnostics.AccountDiagnostics;
import com.hsbc.hbap.obssop.pib.service.diagnostics.DiagnosticEvent;
import com.hsbc.hbap.obssop.pib.service.domain.account.AccountDomainService;
import com.hsbc.hbap.obssop.pib.service.domain.account.WmcIndicatorResolver;
import com.hsbc.hbap.obssop.pib.service.domain.profile.PibProfileDomainService;
import com.hsbc.hbap.obssop.pib.service.exception.DomainException;
import com.hsbc.hbap.obssop.pib.service.model.Account;
import com.hsbc.hbap.obssop.pib.service.model.CustomerProfile;
import com.hsbc.hbap.obssop.pib.service.model.LogonCommand;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;

/** Orchestrates Profile -> Account -> channel response -> isolated asynchronous journal. */
@Service
public class LogonAppServiceImpl implements LogonAppService {

    private static final Logger LOGGER = LoggerFactory.getLogger(LogonAppServiceImpl.class);
    public static final int FIXED_ACCOUNT_COUNT = 200;
    public static final int DAILY_LIMIT_COUNT = 40;

    private final PibProfileDomainService profileDomainService;
    private final AccountDomainService accountDomainService;
    private final AccountAssembler accountAssembler;
    private final AmhLogonResponseFactory amhFactory;
    private final HaseLogonResponseFactory haseFactory;
    private final WriteJournalFacade writeJournalFacade;
    private final ChannelErrorMapper errorMapper;
    private final DemoFieldEncoder fieldEncoder;
    private final WmcIndicatorResolver wmcResolver;
    private final AccountDiagnostics diagnostics;

    @Value("${pib.demo.field-encoding-enabled:true}")
    private boolean fieldEncodingEnabled = true;

    public LogonAppServiceImpl(PibProfileDomainService profileDomainService,
                               AccountDomainService accountDomainService,
                               AccountAssembler accountAssembler,
                               AmhLogonResponseFactory amhFactory,
                               HaseLogonResponseFactory haseFactory,
                               WriteJournalFacade writeJournalFacade,
                               ChannelErrorMapper errorMapper,
                               DemoFieldEncoder fieldEncoder,
                               WmcIndicatorResolver wmcResolver,
                               AccountDiagnostics diagnostics) {
        this.profileDomainService = profileDomainService;
        this.accountDomainService = accountDomainService;
        this.accountAssembler = accountAssembler;
        this.amhFactory = amhFactory;
        this.haseFactory = haseFactory;
        this.writeJournalFacade = writeJournalFacade;
        this.errorMapper = errorMapper;
        this.fieldEncoder = fieldEncoder;
        this.wmcResolver = wmcResolver;
        this.diagnostics = diagnostics;
    }

    @Override
    public ResponseEntity<Object> logon(LogonCommand command) {
        long startNanos = System.nanoTime();
        try {
            CustomerProfile profile = authenticate(command);
            LogonCommand enriched = command.withProfile(profile);
            List<Account> rawAccounts = getAccountList(enriched);
            ResponseEntity<Object> response = formatResponse(enriched, profile, rawAccounts);
            logJournalSafely(enriched, "SUCCESS", "PIB000", elapsedMillis(startNanos));
            return response;
        } catch (DomainException ex) {
            String code = errorMapper.fromDomain(ex.getErrorCode()).codeForChannel(command.channel());
            logJournalSafely(command, "FAILURE", code, elapsedMillis(startNanos));
            throw ex;
        } catch (RuntimeException ex) {
            logJournalSafely(command, "FAILURE", "GENERAL_UNCLASSIFIED_EXCEPTION", elapsedMillis(startNanos));
            throw ex;
        }
    }

    public CustomerProfile authenticate(LogonCommand command) {
        return profileDomainService.authenticate(command);
    }

    public List<Account> getAccountList(LogonCommand command) {
        return accountDomainService.getPibAccounts(command);
    }

    /** Keeps min(size,200) real accounts and pads with semantic padding items to exactly 200. */
    public List<AccountResponseDTO> padAccountResponseDTO(List<AccountResponseDTO> source, int realAccountCount) {
        List<AccountResponseDTO> result = new ArrayList<>(FIXED_ACCOUNT_COUNT);
        int keep = Math.min(Math.max(0, realAccountCount), FIXED_ACCOUNT_COUNT);
        for (int i = 0; i < keep && i < source.size(); i++) {
            result.add(source.get(i));
        }
        while (result.size() < FIXED_ACCOUNT_COUNT) {
            result.add(AccountResponseDTO.padding());
        }
        return result;
    }

    /** Applies channel-specific account field aliases and pads/truncates to 200 items. */
    public List<AccountResponseDTO> formatAccountList(LogonCommand command, List<Account> rawAccounts) {
        int realCount = Math.min(rawAccounts.size(), FIXED_ACCOUNT_COUNT);
        List<Account> displayRaw = rawAccounts.size() > FIXED_ACCOUNT_COUNT
                ? rawAccounts.subList(0, FIXED_ACCOUNT_COUNT) : rawAccounts;
        List<AccountResponseDTO> converted = command.isHase()
                ? accountAssembler.convertToHASEAccountList(displayRaw)
                : accountAssembler.convertToAMHAccountList(displayRaw);
        List<AccountResponseDTO> padded = padAccountResponseDTO(converted, realCount);
        diagnostics.record(DiagnosticEvent.padding(command.requestId(), 0L, rawAccounts.size(),
                realCount, FIXED_ACCOUNT_COUNT - realCount,
                Math.max(0, rawAccounts.size() - FIXED_ACCOUNT_COUNT)));
        return padded;
    }

    public WmcClassification formatWmc(CustomerProfile profile, List<Account> rawAccounts) {
        return new WmcClassification(
                wmcResolver.resolveIndicator(profile, rawAccounts),
                wmcResolver.resolveEncoded(profile, rawAccounts));
    }

    public List<String> appendAccountsToWMC(List<String> wmcAccounts, List<Account> rawAccounts) {
        List<String> result = wmcAccounts == null ? new ArrayList<>() : new ArrayList<>(wmcAccounts);
        result.addAll(wmcResolver.wmcAccountIds(rawAccounts));
        return result;
    }

    public String formatBrokerageName(String nickname) {
        return nickname == null || nickname.isBlank() ? "BROKERAGE" : nickname.trim();
    }

    public ResponseEntity<Object> formatResponse(LogonCommand command, CustomerProfile profile,
                                                 List<Account> rawAccounts) {
        boolean registrationComplete = profileDomainService.isRegistrationComplete(profile);
        return command.isHase()
                ? applyHaseResponse(command, profile, rawAccounts, registrationComplete)
                : applyAmhResponse(command, profile, rawAccounts, registrationComplete);
    }

    public ResponseEntity<Object> applyAmhResponse(LogonCommand command, CustomerProfile profile,
                                                   List<Account> rawAccounts, boolean registrationComplete) {
        AmhLogonResponse response = amhFactory.create(command.requestId(), command.channel(),
                command.namespaceName(), command.permEid());
        WmcClassification wmc = formatWmc(profile, rawAccounts);
        response.setBankNumber(profile.getBankNumber());
        response.setStatus(registrationComplete ? "active" : "inactive");
        response.setChannelIndicator(profile.getChannelIndicator());
        response.setSegmentCodes(profile.getSegmentCodes());
        response.setSpecificCustomerIndicator(" ");
        response.setWmc(wmc.indicator());
        response.setWmcEncoded(wmc.encoded());
        response.setPostRegistrationActionRequiredIndicator(registrationComplete ? "N" : "Y");
        if (!registrationComplete) {
            response.setWarnings(List.of("REGISTRATION_INCOMPLETE"));
        }
        List<AccountResponseDTO> accounts = formatAccountList(command, rawAccounts);
        response.setAccountCount(Math.min(rawAccounts.size(), FIXED_ACCOUNT_COUNT));
        response.setAccounts(accounts);
        response.setDailyTransactionLimit(dailyLimits());
        return ResponseEntity.status(HttpStatus.OK).body(response);
    }

    public ResponseEntity<Object> applyHaseResponse(LogonCommand command, CustomerProfile profile,
                                                    List<Account> rawAccounts, boolean registrationComplete) {
        HaseLogonResponse response = haseFactory.create(command.requestId(),
                command.namespaceName(), command.permEid());
        response.setBankNumber(profile.getBankNumber());
        response.setStatus(registrationComplete ? "active" : "warning");
        response.setConsumerSuffOrPrefixType(
                fieldEncoder.consumerSuffOrPrefixType(!registrationComplete));
        response.setAddressLine1(fieldEncoder.addressLine1(profile.getPermEid()));
        response.setDailyTransactionLimit(dailyLimits());
        int realCount = Math.min(rawAccounts.size(), FIXED_ACCOUNT_COUNT);
        List<AccountResponseDTO> accounts = formatAccountList(command, rawAccounts);
        List<String> emptySlots = List.of("", "", "", "", "");
        response.setAccountCount(realCount);
        response.setAccounts(accounts);
        response.setEmptySlots(emptySlots);
        response.setLogonResponseDetails(
                new HaseLogonResponse.LogonResponseDetails(realCount, accounts, emptySlots));
        response.setWarnings(registrationComplete ? List.of() : List.of("REGISTRATION_INCOMPLETE"));
        boolean privateBanking = rawAccounts.stream()
                .anyMatch(a -> a.getProductType() == Account.ProductType.PRIVATE_BANK);
        response.setRelatedFlags(Map.of(
                "linked", "Y".equalsIgnoreCase(profile.getRelatedFlag()),
                "privateBanking", privateBanking || "Y".equalsIgnoreCase(profile.getRelatedFlag())));
        if (fieldEncodingEnabled) {
            response.setEncodedFields(fieldEncoder.encodedFields(profile.getPermEid()));
        }
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    public void logJournalSafely(LogonCommand command, String resultStatus,
                                 String errorCode, long durationMs) {
        try {
            writeJournalFacade.writeJournal(command, resultStatus, errorCode, durationMs);
        } catch (RuntimeException ex) {
            LOGGER.warn("JOURNAL SUBMIT ISOLATED requestId={} message={}",
                    command.requestId(), ex.getMessage());
        }
    }

    private List<AmhLogonResponse.DailyTransactionLimit> dailyLimits() {
        String[] currencies = {"HKD", "USD", "CNY"};
        List<AmhLogonResponse.DailyTransactionLimit> limits = new ArrayList<>(DAILY_LIMIT_COUNT);
        for (int i = 0; i < DAILY_LIMIT_COUNT; i++) {
            limits.add(new AmhLogonResponse.DailyTransactionLimit(
                    currencies[i % currencies.length], "DAILY", String.valueOf(10000 + i * 1000L)));
        }
        return limits;
    }

    private long elapsedMillis(long startNanos) {
        return TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startNanos);
    }

    /** WMC indicator plus its Base64 encoding. */
    public record WmcClassification(String indicator, String encoded) {
    }
}
