package com.hsbc.hbap.obssop.pib.postlogon.api.service.impl;

import com.hsbc.hbap.obssop.pib.postlogon.api.exception.CreateApiException;
import com.hsbc.hbap.obssop.pib.postlogon.api.infrastructure.dao.CreateRecordDao;
import com.hsbc.hbap.obssop.pib.postlogon.api.model.create.CreateResponse;
import com.hsbc.hbap.obssop.pib.postlogon.api.model.create.CreateTableSpec;
import com.hsbc.hbap.obssop.pib.postlogon.api.service.CreateAppService;
import com.hsbc.hbap.obssop.pib.postlogon.api.validator.DuplicateKeyResolver;
import com.hsbc.hbap.obssop.pib.service.domain.nickname.NicknameCacheService;
import java.sql.SQLException;
import java.util.Locale;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/** Transactional orchestration for one INSERT, key resolution and post-commit cache refresh. */
@Service
public class CreateAppServiceImpl implements CreateAppService {

    private static final Logger LOGGER = LoggerFactory.getLogger(CreateAppServiceImpl.class);

    private final CreateRecordDao dao;
    private final NicknameCacheService nicknameCacheService;

    public CreateAppServiceImpl(CreateRecordDao dao, NicknameCacheService nicknameCacheService) {
        this.dao = dao;
        this.nicknameCacheService = nicknameCacheService;
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRED)
    public CreateResponse create(CreateTableSpec spec, Map<String, Object> validated) {
        long id;
        Map<String, Object> row;
        try {
            id = dao.insert(spec, validated);
            row = dao.findById(spec, id);
        } catch (DuplicateKeyException ex) {
            throw CreateApiException.duplicateKey(DuplicateKeyResolver.resolve(spec, validated, ex));
        } catch (DataIntegrityViolationException ex) {
            if (isDuplicateConstraint(ex)) {
                throw CreateApiException.duplicateKey(DuplicateKeyResolver.resolve(spec, validated, ex));
            }
            throw CreateApiException.internalError();
        }
        if (spec == CreateTableSpec.NICKNAME_RULE) {
            refreshNicknameCacheAfterCommit();
        }
        return new CreateResponse("CREATED", id, spec.getTable(), row);
    }

    /** Best-effort cache refresh after commit; never fails an already committed 201. */
    private void refreshNicknameCacheAfterCommit() {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            refreshQuietly();
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                refreshQuietly();
            }
        });
    }

    private void refreshQuietly() {
        try {
            nicknameCacheService.refresh();
        } catch (RuntimeException ex) {
            LOGGER.warn("PIB_NICKNAME_CACHE_REFRESH_AFTER_COMMIT_FAILED type={}",
                    ex.getClass().getSimpleName());
        }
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
