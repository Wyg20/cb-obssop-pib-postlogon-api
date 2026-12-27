package com.hsbc.hbap.obssop.pib.postlogon.api.model.scenario;

import com.hsbc.hbap.obssop.pib.postlogon.api.model.create.CreateTableSpec;

/** Strict six-step parent-before-child orchestration order. */
public enum ProvisionStep {
    CHANNEL_BANK_MAPPING(1, CreateTableSpec.CHANNEL_BANK_MAPPING),
    CUSTOMER_PROFILE(2, CreateTableSpec.CUSTOMER_PROFILE),
    ACCOUNT(3, CreateTableSpec.ACCOUNT),
    ACCOUNT_PACKAGE(4, CreateTableSpec.ACCOUNT_PACKAGE),
    NICKNAME_RULE(5, CreateTableSpec.NICKNAME_RULE),
    BUSINESS_JOURNAL(6, CreateTableSpec.BUSINESS_JOURNAL);

    private final int step;
    private final CreateTableSpec spec;

    ProvisionStep(int step, CreateTableSpec spec) {
        this.step = step;
        this.spec = spec;
    }

    public int step() {
        return step;
    }

    public CreateTableSpec spec() {
        return spec;
    }

    public String table() {
        return spec.getTable();
    }

    public String path() {
        return "/api/create" + spec.getPath();
    }
}
