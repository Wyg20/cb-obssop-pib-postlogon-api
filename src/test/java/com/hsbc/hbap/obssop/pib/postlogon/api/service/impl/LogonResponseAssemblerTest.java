package com.hsbc.hbap.obssop.pib.postlogon.api.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import com.hsbc.hbap.obssop.pib.postlogon.api.model.AccountResponseDTO;
import com.hsbc.hbap.obssop.pib.postlogon.api.service.impl.LogonAppServiceImpl;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class LogonResponseAssemblerTest {

    private final LogonAppServiceImpl service = new LogonAppServiceImpl(null, null, null,
            null, null, null, null, null, null, null);

    @Test
    void coversFixed200Boundaries() {
        for (int size : new int[]{0, 1, 199, 200, 201, 205}) {
            List<AccountResponseDTO> input = new ArrayList<>();
            for (int i = 0; i < size; i++) {
                AccountResponseDTO dto = new AccountResponseDTO();
                dto.setAccountNumber("ACC-" + i);
                dto.setType("C");
                input.add(dto);
            }
            List<AccountResponseDTO> padded = service.padAccountResponseDTO(input, Math.min(size, 200));
            assertEquals(200, padded.size(), "size=" + size);
            int real = Math.min(size, 200);
            if (real > 0) {
                assertEquals("ACC-0", padded.getFirst().getAccountNumber());
                assertEquals("C", padded.get(real - 1).getType());
            }
            if (real < 200) {
                assertNull(padded.get(real).getType());
                assertEquals("0", padded.get(real).getTypeCode());
                assertEquals("0", padded.get(real).getAccountPortfolioType());
                assertEquals(Boolean.TRUE, padded.get(real).getPaddingIndicator());
            }
        }
    }
}
