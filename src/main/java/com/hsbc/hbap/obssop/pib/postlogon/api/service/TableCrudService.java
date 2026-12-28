package com.hsbc.hbap.obssop.pib.postlogon.api.service;

import com.hsbc.hbap.obssop.pib.postlogon.api.model.create.CreateResponse;
import com.hsbc.hbap.obssop.pib.postlogon.api.model.create.CreateTableSpec;
import com.hsbc.hbap.obssop.pib.postlogon.api.model.table.TableListResponse;
import com.hsbc.hbap.obssop.pib.postlogon.api.model.table.TableQuery;
import java.util.Map;

/** List / detail / patch-update / delete for all six spec-declared tables. */
public interface TableCrudService {

    TableListResponse list(TableQuery q);

    CreateResponse detail(CreateTableSpec spec, long id);

    CreateResponse update(CreateTableSpec spec, long id, Map<String, Object> body);

    CreateResponse delete(CreateTableSpec spec, long id);
}
