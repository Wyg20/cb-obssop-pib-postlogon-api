package com.hsbc.hbap.obssop.pib.postlogon.api.model;

import com.fasterxml.jackson.annotation.JsonAlias;

/** Post-logon JSON request body. Demo field permEid maps to permNetId in the domain layer. */
public class LogonRequest {

    private String permEid = "";
    private String nameSpaceName = "";
    private String channelIndicator = "";

    public String getPermEid() {
        return permEid;
    }

    @JsonAlias({"permNetId", "perm_eid"})
    public void setPermEid(String permEid) {
        this.permEid = permEid == null ? "" : permEid;
    }

    public String getNameSpaceName() {
        return nameSpaceName;
    }

    @JsonAlias({"namespaceName", "namespace"})
    public void setNameSpaceName(String nameSpaceName) {
        this.nameSpaceName = nameSpaceName == null ? "" : nameSpaceName;
    }

    public String getChannelIndicator() {
        return channelIndicator;
    }

    public void setChannelIndicator(String channelIndicator) {
        this.channelIndicator = channelIndicator == null ? "" : channelIndicator;
    }
}
