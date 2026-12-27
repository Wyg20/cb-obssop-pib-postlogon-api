package com.hsbc.hbap.obssop.pib.postlogon.api.service;

import com.hsbc.hbap.obssop.pib.postlogon.api.model.NicknameQueryResponse;

/** Query application service used only by the ikp-sct profile endpoint. */
public interface NicknameQueryAppService {

    NicknameQueryResponse queryByGroupKey(String groupKey, String requestId);
}
