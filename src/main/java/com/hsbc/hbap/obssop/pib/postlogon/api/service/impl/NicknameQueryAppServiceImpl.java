package com.hsbc.hbap.obssop.pib.postlogon.api.service.impl;

import com.hsbc.hbap.obssop.pib.postlogon.api.exception.ApiValidationException;
import com.hsbc.hbap.obssop.pib.postlogon.api.model.NicknameQueryResponse;
import com.hsbc.hbap.obssop.pib.postlogon.api.service.NicknameQueryAppService;
import com.hsbc.hbap.obssop.pib.service.domain.nickname.NicknameCacheService;
import com.hsbc.hbap.obssop.pib.service.model.NicknameRule;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;

/** Local nickname cache query service; empty group schedules exactly one delayed retry. */
@Service
public class NicknameQueryAppServiceImpl implements NicknameQueryAppService {

    private final NicknameCacheService nicknameCacheService;

    public NicknameQueryAppServiceImpl(NicknameCacheService nicknameCacheService) {
        this.nicknameCacheService = nicknameCacheService;
    }

    @Override
    public NicknameQueryResponse queryByGroupKey(String groupKey, String requestId) {
        if (groupKey == null || groupKey.isBlank()) {
            throw new ApiValidationException("groupKey is required",
                    com.hsbc.hbap.obssop.pib.postlogon.api.exception.ChannelErrorCode.REQUEST_PARAM_AMH,
                    Map.of("field", "groupKey", "expected", "non-blank"));
        }
        String trimmed = groupKey.trim();
        List<NicknameRule> rules = nicknameCacheService.findByGroupKey(trimmed);
        List<NicknameQueryResponse.NicknameRuleItem> items = rules.stream()
                .map(rule -> new NicknameQueryResponse.NicknameRuleItem(
                        rule.getGroupKey(), rule.getChannel(), rule.getRuleTemplate(),
                        rule.getDefaultPackageCode(), rule.getPriority()))
                .toList();
        return new NicknameQueryResponse(requestId, trimmed, items, items.isEmpty());
    }
}
