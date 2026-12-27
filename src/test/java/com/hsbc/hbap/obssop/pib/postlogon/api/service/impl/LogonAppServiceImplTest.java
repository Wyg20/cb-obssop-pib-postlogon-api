package com.hsbc.hbap.obssop.pib.postlogon.api.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.hsbc.hbap.obssop.pib.postlogon.api.assembler.AccountAssembler;
import com.hsbc.hbap.obssop.pib.postlogon.api.encoding.DemoFieldEncoder;
import com.hsbc.hbap.obssop.pib.postlogon.api.exception.ChannelErrorMapper;
import com.hsbc.hbap.obssop.pib.postlogon.api.factory.AmhLogonResponseFactory;
import com.hsbc.hbap.obssop.pib.postlogon.api.factory.HaseLogonResponseFactory;
import com.hsbc.hbap.obssop.pib.postlogon.api.service.WriteJournalFacade;
import com.hsbc.hbap.obssop.pib.service.diagnostics.AccountDiagnostics;
import com.hsbc.hbap.obssop.pib.service.domain.account.AccountDomainService;
import com.hsbc.hbap.obssop.pib.service.domain.account.WmcIndicatorResolver;
import com.hsbc.hbap.obssop.pib.service.domain.profile.PibProfileDomainService;
import com.hsbc.hbap.obssop.pib.service.exception.CustomerNotFoundException;
import com.hsbc.hbap.obssop.pib.service.model.CustomerProfile;
import com.hsbc.hbap.obssop.pib.service.model.LogonCommand;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

@ExtendWith(MockitoExtension.class)
class LogonAppServiceImplTest {

    @Mock
    private PibProfileDomainService profileDomainService;
    @Mock
    private AccountDomainService accountDomainService;
    @Mock
    private WriteJournalFacade writeJournalFacade;
    @Mock
    private AccountDiagnostics diagnostics;

    private LogonAppServiceImpl service;
    private LogonCommand command;

    @BeforeEach
    void setUp() {
        service = new LogonAppServiceImpl(profileDomainService, accountDomainService,
                new AccountAssembler(), new AmhLogonResponseFactory(), new HaseLogonResponseFactory(),
                writeJournalFacade, new ChannelErrorMapper(), new DemoFieldEncoder(),
                new WmcIndicatorResolver(), diagnostics);
        command = LogonCommand.of("E100000001", "HBAP", "HBAP", "HBAP", "req-001", "device-001");
    }

    @Test
    void journalRejectionDoesNotChangeSuccessResponse() {
        CustomerProfile profile = profile();
        when(profileDomainService.authenticate(command)).thenReturn(profile);
        when(profileDomainService.isRegistrationComplete(profile)).thenReturn(true);
        when(accountDomainService.getPibAccounts(any(LogonCommand.class))).thenReturn(List.of());
        doThrow(new org.springframework.core.task.TaskRejectedException("full"))
                .when(writeJournalFacade).writeJournal(any(LogonCommand.class), anyString(), anyString(), anyLong());

        ResponseEntity<Object> response = service.logon(command);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals("HBAP", ((com.hsbc.hbap.obssop.pib.postlogon.api.model.AmhLogonResponse)
                response.getBody()).getChannel());
    }

    @Test
    void domainFailureStillWritesFailureJournalAndRethrows() {
        when(profileDomainService.authenticate(command)).thenThrow(new CustomerNotFoundException("E100000001"));

        CustomerNotFoundException ex = assertThrows(CustomerNotFoundException.class, () -> service.logon(command));
        assertEquals("PBE5028", ex.getErrorCode().getPbeCode());
        verify(writeJournalFacade).writeJournal(eq(command), eq("FAILURE"), eq("PBE5028"), anyLong());
    }

    private CustomerProfile profile() {
        CustomerProfile profile = new CustomerProfile();
        profile.setPermEid("E100000001");
        profile.setBankNumber("0004");
        profile.setRegistrationHandler("8");
        profile.setChannelIndicator("N");
        profile.setSpecificCustomerIndicator("1");
        return profile;
    }
}
