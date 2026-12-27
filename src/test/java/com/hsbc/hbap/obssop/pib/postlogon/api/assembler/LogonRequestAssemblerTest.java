package com.hsbc.hbap.obssop.pib.postlogon.api.assembler;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.hsbc.hbap.obssop.pib.postlogon.api.TestHeaders;
import com.hsbc.hbap.obssop.pib.postlogon.api.exception.ApiValidationException;
import com.hsbc.hbap.obssop.pib.postlogon.api.model.LogonRequest;
import com.hsbc.hbap.obssop.pib.service.model.LogonCommand;
import java.util.Map;
import org.junit.jupiter.api.Test;

class LogonRequestAssemblerTest {

    private final LogonRequestAssembler assembler = new LogonRequestAssembler();

    @Test
    void validationOrderStartsWithGroupMember() {
        ApiValidationException ex = assertThrows(ApiValidationException.class,
                () -> assembler.assembleRequest(Map.of("X-HSBC-Chnl-Group-Member", "INVALID",
                        "X-HSBC-Request-Correlation-Id", "bad id"), null));
        assertTrue(ex.getMessage().contains("X-HSBC-Chnl-Group-Member"));
    }

    @Test
    void sessionCorrelationIdOver128ReturnsValidationError() {
        Map<String, String> headers = TestHeaders.hbap("HBAP");
        headers.put("X-HSBC-Session-Correlation-Id", "x".repeat(129));
        ApiValidationException ex = assertThrows(ApiValidationException.class,
                () -> assembler.assembleRequest(headers, request("E100000001", "HBAP")));
        assertTrue(ex.getMessage().contains("128"));
    }

    @Test
    void haseMissingConsumerIdIsRejected() {
        Map<String, String> headers = TestHeaders.hase();
        headers.remove("X-HSBC-Consumer-Id");
        assertThrows(ApiValidationException.class,
                () -> assembler.assembleRequest(headers, request("E100000002", "HASE")));
    }

    @Test
    void hbapCountryCodeMustBeTwoUppercaseLetters() {
        Map<String, String> headers = TestHeaders.hbap("HBAP");
        headers.put("X-HSBC-Chnl-Country-Code", "hk");
        assertThrows(ApiValidationException.class,
                () -> assembler.assembleRequest(headers, request("E100000001", "HBAP")));
    }

    @Test
    void amhIsCanonicalizedToHbacWithOriginalChannelPreserved() {
        LogonCommand command = assembler.assembleRequest(TestHeaders.hbap("AMH"),
                request("E100000001", "HBAP"));
        assertEquals("AMH", command.channel());
        assertEquals("HBAP", command.canonicalChannel());
        assertEquals("E100000001", command.permEid());
        assertEquals("req-hbap-001", command.requestId());
        assertEquals("device-001", command.srcDeviceId());
    }

    @Test
    void namespaceMismatchIsRejected() {
        assertThrows(ApiValidationException.class,
                () -> assembler.assembleRequest(TestHeaders.hbap("HBAP"),
                        request("E100000001", "HASE")));
    }

    @Test
    void permEidFormatIsValidated() {
        assertThrows(ApiValidationException.class,
                () -> assembler.assembleRequest(TestHeaders.hbap("HBAP"),
                        request("BAD-ID", "HBAP")));
    }

    private LogonRequest request(String permEid, String namespace) {
        LogonRequest request = new LogonRequest();
        request.setPermEid(permEid);
        request.setNameSpaceName(namespace);
        return request;
    }
}
