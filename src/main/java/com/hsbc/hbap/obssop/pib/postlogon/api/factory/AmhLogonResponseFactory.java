package com.hsbc.hbap.obssop.pib.postlogon.api.factory;

import com.hsbc.hbap.obssop.pib.postlogon.api.model.AmhLogonResponse;
import org.springframework.stereotype.Component;

/** Creates an AMH/HBAP response with the documented default field values. */
@Component
public class AmhLogonResponseFactory {

    public AmhLogonResponse create(String requestId, String channel, String namespaceName, String permEid) {
        AmhLogonResponse response = new AmhLogonResponse();
        response.setRequestId(requestId);
        response.setChannel(channel);
        response.setNamespaceName(namespaceName);
        response.setPermEid(permEid);
        return response;
    }
}
