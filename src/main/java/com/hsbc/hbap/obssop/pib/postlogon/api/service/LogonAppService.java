package com.hsbc.hbap.obssop.pib.postlogon.api.service;

import com.hsbc.hbap.obssop.pib.service.model.LogonCommand;
import org.springframework.http.ResponseEntity;

/** Application orchestration for the post-logon endpoint. */
public interface LogonAppService {

    ResponseEntity<Object> logon(LogonCommand command);
}
