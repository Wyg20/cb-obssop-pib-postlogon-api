package com.hsbc.hbap.obssop.pib.postlogon.api.model;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.List;

/** HBAP/AMH post-logon success or inactive response (HTTP 200). */
@JsonInclude(JsonInclude.Include.NON_NULL)
public class AmhLogonResponse {

    private String requestId = "";
    private String channel = "";
    private String namespaceName = "";
    private String permEid = "";
    private String bankNumber = "";
    private String status = "active";
    private String errorCode = "";
    private String brc = "";
    private String wmc = "";
    private String wmcEncoded = "IA==";
    private String mpf = "N";
    private String orso = "N";
    private String obsAvailability = "Y";
    private String segmentCodes = "  ";
    private String specificCustomerIndicator = " ";
    private String channelIndicator = "N";
    private boolean resetIndicator;
    private String postRegistrationActionRequiredIndicator = "N";
    private int accountCount;
    private List<AccountResponseDTO> accounts = List.of();
    private List<DailyTransactionLimit> dailyTransactionLimit = List.of();
    private List<String> warnings = List.of();

    public String getRequestId() {
        return requestId;
    }

    public void setRequestId(String requestId) {
        this.requestId = requestId == null ? "" : requestId;
    }

    public String getChannel() {
        return channel;
    }

    public void setChannel(String channel) {
        this.channel = channel == null ? "" : channel;
    }

    public String getNamespaceName() {
        return namespaceName;
    }

    public void setNamespaceName(String namespaceName) {
        this.namespaceName = namespaceName == null ? "" : namespaceName;
    }

    public String getPermEid() {
        return permEid;
    }

    public void setPermEid(String permEid) {
        this.permEid = permEid == null ? "" : permEid;
    }

    public String getBankNumber() {
        return bankNumber;
    }

    public void setBankNumber(String bankNumber) {
        this.bankNumber = bankNumber == null ? "" : bankNumber;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status == null ? "active" : status;
    }

    public String getErrorCode() {
        return errorCode;
    }

    public void setErrorCode(String errorCode) {
        this.errorCode = errorCode == null ? "" : errorCode;
    }

    public String getBrc() {
        return brc;
    }

    public void setBrc(String brc) {
        this.brc = brc == null ? "" : brc;
    }

    public String getWmc() {
        return wmc;
    }

    public void setWmc(String wmc) {
        this.wmc = wmc == null ? "" : wmc;
    }

    public String getWmcEncoded() {
        return wmcEncoded;
    }

    public void setWmcEncoded(String wmcEncoded) {
        this.wmcEncoded = wmcEncoded == null ? "IA==" : wmcEncoded;
    }

    public String getMpf() {
        return mpf;
    }

    public void setMpf(String mpf) {
        this.mpf = mpf == null ? "N" : mpf;
    }

    public String getOrso() {
        return orso;
    }

    public void setOrso(String orso) {
        this.orso = orso == null ? "N" : orso;
    }

    public String getObsAvailability() {
        return obsAvailability;
    }

    public void setObsAvailability(String obsAvailability) {
        this.obsAvailability = obsAvailability == null ? "Y" : obsAvailability;
    }

    public String getSegmentCodes() {
        return segmentCodes;
    }

    public void setSegmentCodes(String segmentCodes) {
        this.segmentCodes = segmentCodes == null ? "  " : segmentCodes;
    }

    public String getSpecificCustomerIndicator() {
        return specificCustomerIndicator;
    }

    public void setSpecificCustomerIndicator(String specificCustomerIndicator) {
        this.specificCustomerIndicator = specificCustomerIndicator == null ? " " : specificCustomerIndicator;
    }

    public String getChannelIndicator() {
        return channelIndicator;
    }

    public void setChannelIndicator(String channelIndicator) {
        this.channelIndicator = channelIndicator == null ? "N" : channelIndicator;
    }

    public boolean isResetIndicator() {
        return resetIndicator;
    }

    public void setResetIndicator(boolean resetIndicator) {
        this.resetIndicator = resetIndicator;
    }

    public String getPostRegistrationActionRequiredIndicator() {
        return postRegistrationActionRequiredIndicator;
    }

    public void setPostRegistrationActionRequiredIndicator(String value) {
        this.postRegistrationActionRequiredIndicator = value == null ? "N" : value;
    }

    public int getAccountCount() {
        return accountCount;
    }

    public void setAccountCount(int accountCount) {
        this.accountCount = accountCount;
    }

    public List<AccountResponseDTO> getAccounts() {
        return accounts;
    }

    public void setAccounts(List<AccountResponseDTO> accounts) {
        this.accounts = accounts == null ? List.of() : accounts;
    }

    public List<DailyTransactionLimit> getDailyTransactionLimit() {
        return dailyTransactionLimit;
    }

    public void setDailyTransactionLimit(List<DailyTransactionLimit> dailyTransactionLimit) {
        this.dailyTransactionLimit = dailyTransactionLimit == null ? List.of() : dailyTransactionLimit;
    }

    public List<String> getWarnings() {
        return warnings;
    }

    public void setWarnings(List<String> warnings) {
        this.warnings = warnings == null ? List.of() : warnings;
    }

    /** Deterministic demo daily transaction limit item. */
    public record DailyTransactionLimit(String currency, String limitType, String amount) {
    }
}
