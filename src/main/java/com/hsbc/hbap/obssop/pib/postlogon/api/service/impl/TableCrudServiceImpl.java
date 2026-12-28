package com.hsbc.hbap.obssop.pib.postlogon.api.service.impl;

import com.hsbc.hbap.obssop.pib.postlogon.api.exception.CreateApiException;
import com.hsbc.hbap.obssop.pib.postlogon.api.infrastructure.dao.TableQueryDao;
import com.hsbc.hbap.obssop.pib.postlogon.api.model.create.CreateResponse;
import com.hsbc.hbap.obssop.pib.postlogon.api.model.create.CreateTableSpec;
import com.hsbc.hbap.obssop.pib.postlogon.api.model.table.TableListResponse;
import com.hsbc.hbap.obssop.pib.postlogon.api.model.table.TableQuery;
import com.hsbc.hbap.obssop.pib.postlogon.api.service.TableCrudService;
import com.hsbc.hbap.obssop.pib.postlogon.api.validator.DuplicateKeyResolver;
import com.hsbc.hbap.obssop.pib.postlogon.api.validator.ReferenceIntegrityChecker;
import com.hsbc.hbap.obssop.pib.postlogon.api.validator.TableQueryValidator;
import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Transactional CRUD orchestration with isomorphic responses and stable 404/409 codes. */
@Service
public class TableCrudServiceImpl implements TableCrudService {

    private final TableQueryDao dao;
    private final TableQueryValidator queryValidator;
    private final ReferenceIntegrityChecker referenceChecker;

    public TableCrudServiceImpl(TableQueryDao dao, TableQueryValidator queryValidator,
                                ReferenceIntegrityChecker referenceChecker) {
        this.dao = dao;
        this.queryValidator = queryValidator;
        this.referenceChecker = referenceChecker;
    }

    @Override
    @Transactional(readOnly = true)
    public TableListResponse list(TableQuery q) {
        List<Map<String, Object>> items = dao.list(q);
        long total = dao.count(q);
        return new TableListResponse("OK", q.spec().getTable(), items, q.page(), q.size(), total);
    }

    @Override
    @Transactional(readOnly = true)
    public CreateResponse detail(CreateTableSpec spec, long id) {
        return new CreateResponse("OK", id, spec.getTable(), requireRow(spec, id));
    }

    @Override
    @Transactional
    public CreateResponse update(CreateTableSpec spec, long id, Map<String, Object> body) {
        Map<String, Object> current = requireRow(spec, id);
        Map<String, Object> patch = queryValidator.validatePatch(spec, body);
        referenceChecker.validatePatch(spec, patch, current);
        Map<String, Object> merged = new LinkedHashMap<>(current);
        merged.putAll(patch);
        try {
            dao.update(spec, id, patch);
        } catch (DuplicateKeyException ex) {
            throw CreateApiException.duplicateKey(DuplicateKeyResolver.resolve(spec, merged, ex));
        } catch (DataIntegrityViolationException ex) {
            if (isDuplicateConstraint(ex)) {
                throw CreateApiException.duplicateKey(DuplicateKeyResolver.resolve(spec, merged, ex));
            }
            throw CreateApiException.internalError();
        }
        return new CreateResponse("UPDATED", id, spec.getTable(), dao.findById(spec, id));
    }

    @Override
    @Transactional
    public CreateResponse delete(CreateTableSpec spec, long id) {
        Map<String, Object> row = requireRow(spec, id);
        referenceChecker.assertNotReferenced(spec, id, row);
        dao.delete(spec, id);
        return new CreateResponse("DELETED", id, spec.getTable(), row);
    }

    private Map<String, Object> requireRow(CreateTableSpec spec, long id) {
        Map<String, Object> row = dao.findById(spec, id);
        if (row == null) {
            throw CreateApiException.notFound("Row not found: " + spec.getTable() + " id=" + id);
        }
        return row;
    }

    private static boolean isDuplicateConstraint(Throwable ex) {
        Throwable current = ex;
        while (current != null) {
            if (current instanceof SQLException sqlEx) {
                String state = sqlEx.getSQLState() == null ? "" : sqlEx.getSQLState().toUpperCase(Locale.ROOT);
                if (sqlEx.getErrorCode() == 1062 || "23000".equals(state) || "23505".equals(state)) {
                    return true;
                }
            }
            current = current.getCause();
        }
        return false;
    }
}
