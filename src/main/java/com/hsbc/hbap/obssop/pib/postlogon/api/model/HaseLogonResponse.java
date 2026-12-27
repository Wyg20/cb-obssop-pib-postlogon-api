package com.hsbc.hbap.obssop.pib.postlogon.api.model;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.List;
import java.util.Map;

/** HASE post-logon success or warning response (HTTP 201). */
@JsonInclude(JsonInclude.Include.NON_NULL)
public class HaseLogonResponse {

    private String requestId = "";
    private String channel = "HASE";
    private String namespaceName = "";
    private String permEid = "";
    private String bankNumber = "";
    private String status = "active";
    private String errorCode = "";
    private String brc = "";
    private String priority = "N";
    private int subType;
    private String consumerSuffOrPrefixType = "Tg==";
    private String addressLine1 = "";
    private int accountCount;
    private List<AccountResponseDTO> accounts = List.of();
    private List<String> emptySlots = List.of("", "", "", "", "");
    private LogonResponseDetails logonResponseDetails;
    private List<String> warnings = List.of();
    private List<AmhLogonResponse.DailyTransactionLimit> dailyTransactionLimit = List.of();
    private Map<String, Boolean> relatedFlags = Map.of();
    private Map<String, String> encodedFields = Map.of();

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
        this.channel = channel == null ? "HASE" : channel;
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

    public String getPriority() {
        return priority;
    }

    public void setPriority(String priority) {
        this.priority = priority == null ? "N" : priority;
    }

    public int getSubType() {
        return subType;
    }

    public void setSubType(int subType) {
        this.subType = subType;
    }

    public String getConsumerSuffOrPrefixType() {
        return consumerSuffOrPrefixType;
    }

    public void setConsumerSuffOrPrefixType(String consumerSuffOrPrefixType) {
        this.consumerSuffOrPrefixType = consumerSuffOrPrefixType == null ? "Tg==" : consumerSuffOrPrefixType;
    }

    public String getAddressLine1() {
        return addressLine1;
    }

    public void setAddressLine1(String addressLine1) {
        this.addressLine1 = addressLine1 == null ? "" : addressLine1;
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

    public List<String> getEmptySlots() {
        return emptySlots;
    }

    public void setEmptySlots(List<String> emptySlots) {
        this.emptySlots = emptySlots == null ? List.of("", "", "", "", "") : emptySlots;
    }

    public LogonResponseDetails getLogonResponseDetails() {
        return logonResponseDetails;
    }

    public void setLogonResponseDetails(LogonResponseDetails logonResponseDetails) {
        this.logonResponseDetails = logonResponseDetails;
    }

    public List<String> getWarnings() {
        return warnings;
    }

    public void setWarnings(List<String> warnings) {
        this.warnings = warnings == null ? List.of() : warnings;
    }

    public List<AmhLogonResponse.DailyTransactionLimit> getDailyTransactionLimit() {
        return dailyTransactionLimit;
    }

    public void setDailyTransactionLimit(List<AmhLogonResponse.DailyTransactionLimit> dailyTransactionLimit) {
        this.dailyTransactionLimit = dailyTransactionLimit == null ? List.of() : dailyTransactionLimit;
    }

    public Map<String, Boolean> getRelatedFlags() {
        return relatedFlags;
    }

    public void setRelatedFlags(Map<String, Boolean> relatedFlags) {
        this.relatedFlags = relatedFlags == null ? Map.of() : relatedFlags;
    }

    public Map<String, String> getEncodedFields() {
        return encodedFields;
    }

    public void setEncodedFields(Map<String, String> encodedFields) {
        this.encodedFields = encodedFields == null ? Map.of() : encodedFields;
    }

    /** HASE logonResponseDetails wrapper carrying the real account count and 5 empty slots. */
    public record LogonResponseDetails(
            int numberOfConsumerAccountDtl,
            List<AccountResponseDTO> consumerAccountDtl,
            List<String> emptySlots
    ) {
    }
}
