package com.hsbc.hbap.obssop.pib.postlogon.api.model;

import java.util.List;

/** Response for the ikp-sct nickname query endpoint. */
public record NicknameQueryResponse(
        String requestId,
        String groupKey,
        List<NicknameRuleItem> rules,
        boolean empty
) {

    public record NicknameRuleItem(
            String groupKey,
            String channel,
            String ruleTemplate,
            String defaultPackageCode,
            int priority
    ) {
    }
}
