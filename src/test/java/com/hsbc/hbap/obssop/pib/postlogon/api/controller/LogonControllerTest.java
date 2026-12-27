package com.hsbc.hbap.obssop.pib.postlogon.api.controller;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hsbc.hbap.obssop.pib.postlogon.api.TestHeaders;
import com.hsbc.hbap.obssop.pib.postlogon.api.config.tlr.TlrLogBuffer;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class LogonControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private TlrLogBuffer tlrLogBuffer;

    @Test
    void e1HbapReturns200With200AccountsAndAmhDefaults() throws Exception {
        mockMvc.perform(post("/v1/customer-logon")
                        .contentType(MediaType.APPLICATION_JSON)
                        .headers(headers(TestHeaders.hbap("HBAP")))
                        .content(TestHeaders.body("E100000001", "HBAP")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.channel").value("HBAP"))
                .andExpect(jsonPath("$.status").value("active"))
                .andExpect(jsonPath("$.mpf").value("N"))
                .andExpect(jsonPath("$.orso").value("N"))
                .andExpect(jsonPath("$.obsAvailability").value("Y"))
                .andExpect(jsonPath("$.wmcEncoded").value("IA=="))
                .andExpect(jsonPath("$.accountCount").value(11))
                .andExpect(jsonPath("$.accounts", hasSize(200)))
                .andExpect(jsonPath("$.dailyTransactionLimit", hasSize(40)))
                .andExpect(jsonPath("$.postRegistrationActionRequiredIndicator").value("N"))
                .andExpect(jsonPath("$.accounts[0].accountNumber").value("E1DEP001"))
                .andExpect(jsonPath("$.accounts[11].type").doesNotExist())
                .andExpect(jsonPath("$.accounts[11].accountPortfolioType").value("0"));
    }

    @Test
    void amhChannelReturns200WithChannelAmh() throws Exception {
        mockMvc.perform(post("/v1/customer-logon")
                        .contentType(MediaType.APPLICATION_JSON)
                        .headers(headers(TestHeaders.hbap("AMH")))
                        .content(TestHeaders.body("E100000001", "HBAP")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.channel").value("AMH"))
                .andExpect(jsonPath("$.accountCount").value(11))
                .andExpect(jsonPath("$.accounts[0].accountSubType").exists());
    }

    @Test
    void e2HaseReturns201WithEncodedFieldsAndFiveEmptySlots() throws Exception {
        MvcResult result = mockMvc.perform(post("/v1/customer-logon")
                        .contentType(MediaType.APPLICATION_JSON)
                        .headers(headers(TestHeaders.hase()))
                        .content(TestHeaders.body("E100000002", "HASE")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.channel").value("HASE"))
                .andExpect(jsonPath("$.warnings", hasSize(0)))
                .andExpect(jsonPath("$.consumerSuffOrPrefixType").value("Tg=="))
                .andExpect(jsonPath("$.logonResponseDetails.numberOfConsumerAccountDtl").value(4))
                .andExpect(jsonPath("$.logonResponseDetails.consumerAccountDtl", hasSize(200)))
                .andExpect(jsonPath("$.logonResponseDetails.emptySlots", hasSize(5)))
                .andExpect(jsonPath("$.accounts[0].consumerAccountNumber").value("E2DEP001"))
                .andExpect(jsonPath("$.accounts[3].consumerAccountNumber").value("E2PB001"))
                .andExpect(jsonPath("$.relatedFlags.privateBanking").value(true))
                .andExpect(jsonPath("$.dailyTransactionLimit", hasSize(40)))
                .andReturn();
        JsonNode body = objectMapper.readTree(result.getResponse().getContentAsString());
        String decodedAddress = new String(Base64.getDecoder().decode(body.get("addressLine1").asText()),
                StandardCharsets.UTF_8);
        org.junit.jupiter.api.Assertions.assertEquals(30, decodedAddress.length());
    }

    @Test
    void e3DeletedReturnsInactive200ForAmhAndWarning201ForHase() throws Exception {
        mockMvc.perform(post("/v1/customer-logon")
                        .contentType(MediaType.APPLICATION_JSON)
                        .headers(headers(TestHeaders.hbap("HBAP")))
                        .content(TestHeaders.body("E100000003", "HBAP")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("inactive"))
                .andExpect(jsonPath("$.errorCode").value("PBE5884"))
                .andExpect(jsonPath("$.brc").value("PBE588430"));

        mockMvc.perform(post("/v1/customer-logon")
                        .contentType(MediaType.APPLICATION_JSON)
                        .headers(headers(TestHeaders.hase()))
                        .content(TestHeaders.body("E100000003", "HASE")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("warning"))
                .andExpect(jsonPath("$.warnings[0]").value("PBE5884/300"));
    }

    @Test
    void e4SuspendedReturnsInactive200AndWarning201() throws Exception {
        mockMvc.perform(post("/v1/customer-logon")
                        .contentType(MediaType.APPLICATION_JSON)
                        .headers(headers(TestHeaders.hbap("HBAP")))
                        .content(TestHeaders.body("E100000004", "HBAP")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("inactive"))
                .andExpect(jsonPath("$.errorCode").value("PBE5809"))
                .andExpect(jsonPath("$.brc").value("PBE580930"));

        mockMvc.perform(post("/v1/customer-logon")
                        .contentType(MediaType.APPLICATION_JSON)
                        .headers(headers(TestHeaders.hase()))
                        .content(TestHeaders.body("E100000004", "HASE")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("warning"))
                .andExpect(jsonPath("$.warnings[0]").value("PBE5809/300"));
    }

    @Test
    void e5MissingProfileReturns404WithBrc() throws Exception {
        mockMvc.perform(post("/v1/customer-logon")
                        .contentType(MediaType.APPLICATION_JSON)
                        .headers(headers(TestHeaders.hbap("HBAP")))
                        .content(TestHeaders.body("E100000005", "HBAP")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode").value("PBE5028"))
                .andExpect(jsonPath("$.brc").value("PBE502800"));

        mockMvc.perform(post("/v1/customer-logon")
                        .contentType(MediaType.APPLICATION_JSON)
                        .headers(headers(TestHeaders.hase()))
                        .content(TestHeaders.body("E100000005", "HASE")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode").value("PBE5028"));
    }

    @Test
    void registrationHandlerHeaderCannotTamperMissingProfile404() throws Exception {
        Map<String, String> tamperedHbap = TestHeaders.hbap("HBAP");
        tamperedHbap.put("X-HSBC-Registration-Handler", "9");
        mockMvc.perform(post("/v1/customer-logon")
                        .contentType(MediaType.APPLICATION_JSON)
                        .headers(headers(tamperedHbap))
                        .content(TestHeaders.body("E100000005", "HBAP")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode").value("PBE5028"))
                .andExpect(jsonPath("$.brc").value("PBE502800"));

        Map<String, String> tamperedHase = TestHeaders.hase();
        tamperedHase.put("X-HSBC-Registration-Handler", "9");
        mockMvc.perform(post("/v1/customer-logon")
                        .contentType(MediaType.APPLICATION_JSON)
                        .headers(headers(tamperedHase))
                        .content(TestHeaders.body("E100000005", "HASE")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode").value("PBE5028"))
                .andExpect(jsonPath("$.brc").value("PBE502800"));
    }

    @Test
    void e6AccountPackageDegradationKeepsAllAccounts() throws Exception {
        mockMvc.perform(post("/v1/customer-logon")
                        .contentType(MediaType.APPLICATION_JSON)
                        .headers(headers(TestHeaders.hbap("HBAP")))
                        .content(TestHeaders.body("E100000006", "HBAP")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accountCount").value(3))
                .andExpect(jsonPath("$.accounts", hasSize(200)))
                .andExpect(jsonPath("$.accounts[1].packageCode").value(""))
                .andExpect(jsonPath("$.accounts[2].packageCode").value("PKG_E6_OK"));
    }

    @Test
    void e7Truncates205AccountsTo200DisplayItems() throws Exception {
        mockMvc.perform(post("/v1/customer-logon")
                        .contentType(MediaType.APPLICATION_JSON)
                        .headers(headers(TestHeaders.hase()))
                        .content(TestHeaders.body("E100000007", "HASE")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.logonResponseDetails.numberOfConsumerAccountDtl").value(200))
                .andExpect(jsonPath("$.logonResponseDetails.consumerAccountDtl", hasSize(200)))
                .andExpect(jsonPath("$.accounts[199].paddingIndicator").value(false));
    }

    @Test
    void validationErrorsUseChannelSpecific400Codes() throws Exception {
        Map<String, String> badGroup = TestHeaders.hbap("HBAP");
        badGroup.put("X-HSBC-Chnl-Group-Member", "INVALID");
        mockMvc.perform(post("/v1/customer-logon")
                        .contentType(MediaType.APPLICATION_JSON)
                        .headers(headers(badGroup))
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("HBAP_RQ400"))
                .andExpect(jsonPath("$.brc").value("HBAP_RQ40"));

        Map<String, String> longSession = TestHeaders.hase();
        longSession.put("X-HSBC-Session-Correlation-Id", "s".repeat(129));
        mockMvc.perform(post("/v1/customer-logon")
                        .contentType(MediaType.APPLICATION_JSON)
                        .headers(headers(longSession))
                        .content(TestHeaders.body("E100000002", "HASE")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("HASE_CBI400"));
    }

    @Test
    void actuatorEndpointsAreAvailable() throws Exception {
        mockMvc.perform(get("/actuator/health")).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
        mockMvc.perform(get("/actuator/info")).andExpect(status().isOk());
        mockMvc.perform(get("/actuator/health/liveness")).andExpect(status().isOk());
        mockMvc.perform(get("/actuator/health/readiness")).andExpect(status().isOk());
        org.junit.jupiter.api.Assertions.assertTrue(tlrLogBuffer.size() > 0);
    }

    private org.springframework.http.HttpHeaders headers(Map<String, String> map) {
        org.springframework.http.HttpHeaders headers = new org.springframework.http.HttpHeaders();
        map.forEach(headers::set);
        return headers;
    }
}
