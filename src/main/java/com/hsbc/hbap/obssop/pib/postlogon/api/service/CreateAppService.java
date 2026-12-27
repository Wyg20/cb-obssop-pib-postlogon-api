package com.hsbc.hbap.obssop.pib.postlogon.api.service;

import com.hsbc.hbap.obssop.pib.postlogon.api.model.create.CreateResponse;
import com.hsbc.hbap.obssop.pib.postlogon.api.model.create.CreateTableSpec;
import java.util.Map;

/** Application service boundary for creating one row in a writable table. */
public interface CreateAppService {

    CreateResponse create(CreateTableSpec spec, Map<String, Object> validated);
}
