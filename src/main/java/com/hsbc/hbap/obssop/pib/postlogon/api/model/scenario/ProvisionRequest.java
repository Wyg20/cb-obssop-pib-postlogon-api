package com.hsbc.hbap.obssop.pib.postlogon.api.model.scenario;

/** Optional provisioning body; a null/blank channel defaults to HBAP. */
public record ProvisionRequest(String channel) {

    public String channelOr(String fallback) {
        return channel == null || channel.isBlank() ? fallback : channel;
    }
}
