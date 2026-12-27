package com.hsbc.hbap.obssop.pib.postlogon.api.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles({"test", "ikp-sct"})
class NicknameControllerProfileTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void returnsNicknameRulesForKnownGroup() throws Exception {
        mockMvc.perform(post("/api/nicknames/queryNicknameByGroupKey")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"groupKey\":\"E100000001_HBAP\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.groupKey").value("E100000001_HBAP"))
                .andExpect(jsonPath("$.empty").value(false))
                .andExpect(jsonPath("$.rules.length()").value(2));
    }

    @Test
    void emptyGroupReturns200WithEmptyFlag() throws Exception {
        mockMvc.perform(post("/api/nicknames/queryNicknameByGroupKey")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"groupKey\":\"E100000007_HASE\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.empty").value(true));
    }

    @Test
    void missingGroupKeyReturns400() throws Exception {
        mockMvc.perform(post("/api/nicknames/queryNicknameByGroupKey")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("HBAP_RQ400"));
    }
}
