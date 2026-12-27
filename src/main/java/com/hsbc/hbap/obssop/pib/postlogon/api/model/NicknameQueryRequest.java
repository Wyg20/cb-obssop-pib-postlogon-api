package com.hsbc.hbap.obssop.pib.postlogon.api.model;

/** Request body for the ikp-sct nickname query endpoint. */
public class NicknameQueryRequest {

    private String groupKey = "";

    public String getGroupKey() {
        return groupKey;
    }

    public void setGroupKey(String groupKey) {
        this.groupKey = groupKey == null ? "" : groupKey;
    }
}
