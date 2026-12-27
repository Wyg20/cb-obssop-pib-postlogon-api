package com.hsbc.hbap.obssop.pib.postlogon.api.factory;

import com.hsbc.hbap.obssop.pib.postlogon.api.model.HaseLogonResponse;
import org.springframework.stereotype.Component;

/** Creates a HASE response with the documented default field values. */
@Component
public class HaseLogonResponseFactory {

    public HaseLogonResponse create(String requestId, String namespaceName, String permEid) {
        HaseLogonResponse response = new HaseLogonResponse();
        response.setRequestId(requestId);
        response.setChannel("HASE");
        response.setNamespaceName(namespaceName);
        response.setPermEid(permEid);
        return response;
    }
}
