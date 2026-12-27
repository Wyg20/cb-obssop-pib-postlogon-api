package com.hsbc.hbap.obssop.pib.postlogon.api.model;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.math.BigDecimal;

/** Channel-neutral account response DTO; channel-specific field aliases are applied by AccountAssembler. */
@JsonInclude(JsonInclude.Include.NON_NULL)
public class AccountResponseDTO {

    private String accountNumber = "";
    private String consumerAccountNumber = "";
    private String profileAccountNumber = "";
    private String consumerProfileAccountNumber = "";
    private String nickname = "";
    private String consumerAccountNickname = "";
    private String status = "";
    private String consumerAccountStatus = "";
    private String type = "";
    private String typeCode = "";
    private String accountType = "";
    private String accountSubType = "";
    private String accountPortfolioType = "";
    private String accountCustIDNumber = "";
    private String fiProductDescription = "";
    private String accountCustIDType = "";
    private String informationTimeFormatCode = "";
    private String currency = "";
    private BigDecimal balance = BigDecimal.ZERO;
    private String relatedFlag = "N";
    private String packageCode = "";
    private String groupNumber = "";
    private String referenceCcyCode = "";
    private String portfolioId = "";
    private String transactionAuthority = "";
    private String tmdCode = "";
    private String collateralIndicator = "";
    private String gwIndicator = "";
    private String activationStatus = "";
    private Boolean paddingIndicator = Boolean.FALSE;
    private boolean degraded;

    public static AccountResponseDTO padding() {
        AccountResponseDTO dto = new AccountResponseDTO();
        dto.setType(null);
        dto.setTypeCode("0");
        dto.setAccountPortfolioType("0");
        dto.setAccountNumber("");
        dto.setNickname("");
        dto.setCurrency("");
        dto.setBalance(BigDecimal.ZERO);
        dto.setPaddingIndicator(Boolean.TRUE);
        return dto;
    }

    public String getAccountNumber() {
        return accountNumber;
    }

    public void setAccountNumber(String accountNumber) {
        this.accountNumber = accountNumber == null ? "" : accountNumber;
    }

    public String getConsumerAccountNumber() {
        return consumerAccountNumber;
    }

    public void setConsumerAccountNumber(String consumerAccountNumber) {
        this.consumerAccountNumber = consumerAccountNumber == null ? "" : consumerAccountNumber;
    }

    public String getProfileAccountNumber() {
        return profileAccountNumber;
    }

    public void setProfileAccountNumber(String profileAccountNumber) {
        this.profileAccountNumber = profileAccountNumber == null ? "" : profileAccountNumber;
    }

    public String getConsumerProfileAccountNumber() {
        return consumerProfileAccountNumber;
    }

    public void setConsumerProfileAccountNumber(String consumerProfileAccountNumber) {
        this.consumerProfileAccountNumber = consumerProfileAccountNumber == null ? "" : consumerProfileAccountNumber;
    }

    public String getNickname() {
        return nickname;
    }

    public void setNickname(String nickname) {
        this.nickname = nickname == null ? "" : nickname;
    }

    public String getConsumerAccountNickname() {
        return consumerAccountNickname;
    }

    public void setConsumerAccountNickname(String consumerAccountNickname) {
        this.consumerAccountNickname = consumerAccountNickname == null ? "" : consumerAccountNickname;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status == null ? "" : status;
    }

    public String getConsumerAccountStatus() {
        return consumerAccountStatus;
    }

    public void setConsumerAccountStatus(String consumerAccountStatus) {
        this.consumerAccountStatus = consumerAccountStatus == null ? "" : consumerAccountStatus;
    }

    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public String getTypeCode() {
        return typeCode;
    }

    public void setTypeCode(String typeCode) {
        this.typeCode = typeCode == null ? "" : typeCode;
    }

    public String getAccountType() {
        return accountType;
    }

    public void setAccountType(String accountType) {
        this.accountType = accountType == null ? "" : accountType;
    }

    public String getAccountSubType() {
        return accountSubType;
    }

    public void setAccountSubType(String accountSubType) {
        this.accountSubType = accountSubType == null ? "" : accountSubType;
    }

    public String getAccountPortfolioType() {
        return accountPortfolioType;
    }

    public void setAccountPortfolioType(String accountPortfolioType) {
        this.accountPortfolioType = accountPortfolioType;
    }

    public String getAccountCustIDNumber() {
        return accountCustIDNumber;
    }

    public void setAccountCustIDNumber(String accountCustIDNumber) {
        this.accountCustIDNumber = accountCustIDNumber == null ? "" : accountCustIDNumber;
    }

    public String getFiProductDescription() {
        return fiProductDescription;
    }

    public void setFiProductDescription(String fiProductDescription) {
        this.fiProductDescription = fiProductDescription == null ? "" : fiProductDescription;
    }

    public String getAccountCustIDType() {
        return accountCustIDType;
    }

    public void setAccountCustIDType(String accountCustIDType) {
        this.accountCustIDType = accountCustIDType == null ? "" : accountCustIDType;
    }

    public String getInformationTimeFormatCode() {
        return informationTimeFormatCode;
    }

    public void setInformationTimeFormatCode(String informationTimeFormatCode) {
        this.informationTimeFormatCode = informationTimeFormatCode == null ? "" : informationTimeFormatCode;
    }

    public String getCurrency() {
        return currency;
    }

    public void setCurrency(String currency) {
        this.currency = currency == null ? "" : currency;
    }

    public BigDecimal getBalance() {
        return balance;
    }

    public void setBalance(BigDecimal balance) {
        this.balance = balance == null ? BigDecimal.ZERO : balance;
    }

    public String getRelatedFlag() {
        return relatedFlag;
    }

    public void setRelatedFlag(String relatedFlag) {
        this.relatedFlag = relatedFlag == null ? "N" : relatedFlag;
    }

    public String getPackageCode() {
        return packageCode;
    }

    public void setPackageCode(String packageCode) {
        this.packageCode = packageCode == null ? "" : packageCode;
    }

    public String getGroupNumber() {
        return groupNumber;
    }

    public void setGroupNumber(String groupNumber) {
        this.groupNumber = groupNumber == null ? "" : groupNumber;
    }

    public String getReferenceCcyCode() {
        return referenceCcyCode;
    }

    public void setReferenceCcyCode(String referenceCcyCode) {
        this.referenceCcyCode = referenceCcyCode == null ? "" : referenceCcyCode;
    }

    public String getPortfolioId() {
        return portfolioId;
    }

    public void setPortfolioId(String portfolioId) {
        this.portfolioId = portfolioId == null ? "" : portfolioId;
    }

    public String getTransactionAuthority() {
        return transactionAuthority;
    }

    public void setTransactionAuthority(String transactionAuthority) {
        this.transactionAuthority = transactionAuthority == null ? "" : transactionAuthority;
    }

    public String getTmdCode() {
        return tmdCode;
    }

    public void setTmdCode(String tmdCode) {
        this.tmdCode = tmdCode == null ? "" : tmdCode;
    }

    public String getCollateralIndicator() {
        return collateralIndicator;
    }

    public void setCollateralIndicator(String collateralIndicator) {
        this.collateralIndicator = collateralIndicator == null ? "" : collateralIndicator;
    }

    public String getGwIndicator() {
        return gwIndicator;
    }

    public void setGwIndicator(String gwIndicator) {
        this.gwIndicator = gwIndicator == null ? "" : gwIndicator;
    }

    public String getActivationStatus() {
        return activationStatus;
    }

    public void setActivationStatus(String activationStatus) {
        this.activationStatus = activationStatus == null ? "" : activationStatus;
    }

    public Boolean getPaddingIndicator() {
        return paddingIndicator;
    }

    public void setPaddingIndicator(Boolean paddingIndicator) {
        this.paddingIndicator = paddingIndicator;
    }

    public boolean isDegraded() {
        return degraded;
    }

    public void setDegraded(boolean degraded) {
        this.degraded = degraded;
    }
}
