package com.hsbc.hbap.obssop.pib.postlogon.api.assembler;

import com.hsbc.hbap.obssop.pib.postlogon.api.model.AccountResponseDTO;
import com.hsbc.hbap.obssop.pib.service.model.Account;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Component;

/** Converts domain accounts into channel-specific response DTOs. */
@Component
public class AccountAssembler {

    public List<AccountResponseDTO> convertToAMHAccountList(List<Account> accounts) {
        List<AccountResponseDTO> result = new ArrayList<>();
        for (Account account : accounts) {
            AccountResponseDTO dto = baseDto(account);
            dto.setAccountSubType(account.getAccountPortfolioType());
            dto.setAccountPortfolioType(account.getAccountPortfolioType());
            result.add(dto);
        }
        return result;
    }

    public List<AccountResponseDTO> convertToHASEAccountList(List<Account> accounts) {
        List<AccountResponseDTO> result = new ArrayList<>();
        for (Account account : accounts) {
            AccountResponseDTO dto = baseDto(account);
            dto.setConsumerAccountNumber(account.getAccountId());
            dto.setConsumerProfileAccountNumber(account.getAccountId());
            dto.setConsumerAccountNickname(account.getNickname());
            dto.setConsumerAccountStatus(account.getAccountStatus());
            dto.setTypeCode(account.getProductTypeCode().isBlank()
                    ? account.getProductType().getLegacyCode() : account.getProductTypeCode());
            dto.setAccountCustIDNumber(account.getFiProductDescription());
            dto.setFiProductDescription(account.getFiProductDescription());
            dto.setAccountCustIDType(account.getInformationTimeFormatCode());
            dto.setInformationTimeFormatCode(account.getInformationTimeFormatCode());
            result.add(dto);
        }
        return result;
    }

    private AccountResponseDTO baseDto(Account account) {
        AccountResponseDTO dto = new AccountResponseDTO();
        dto.setAccountNumber(account.getAccountId());
        dto.setProfileAccountNumber(account.getAccountId());
        dto.setNickname(account.getNickname());
        dto.setStatus(account.getAccountStatus());
        dto.setType(account.getProductType().getLegacyCode());
        dto.setTypeCode(account.getProductTypeCode().isBlank()
                ? account.getProductType().getLegacyCode() : account.getProductTypeCode());
        dto.setAccountType(account.getAccountType());
        dto.setAccountPortfolioType(account.getAccountPortfolioType());
        dto.setCurrency(account.getCurrency());
        dto.setBalance(account.getBalance());
        dto.setRelatedFlag(account.getRelatedFlag());
        dto.setPackageCode(account.getPackageCode());
        dto.setGroupNumber(account.getGroupNumber());
        dto.setReferenceCcyCode(account.getReferenceCcyCode());
        dto.setPortfolioId(account.getPortfolioId());
        dto.setTransactionAuthority(account.getTransactionAuthority());
        dto.setTmdCode(account.getTmdCode());
        dto.setCollateralIndicator(account.getCollateralIndicator());
        dto.setGwIndicator(account.getGwIndicator());
        dto.setActivationStatus(account.getActivationStatus());
        dto.setPaddingIndicator(Boolean.FALSE);
        dto.setDegraded(account.isPackageFallback());
        return dto;
    }
}
