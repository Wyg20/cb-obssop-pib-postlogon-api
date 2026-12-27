-- H2 MySQL-mode test schema matching sql/pib-schema.sql
CREATE TABLE IF NOT EXISTS pib_channel_bank_mapping (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  channel VARCHAR(16) NOT NULL,
  bank_number VARCHAR(8) NOT NULL,
  namespace_name VARCHAR(16) NOT NULL,
  enabled CHAR(1) NOT NULL DEFAULT 'Y',
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT uk_channel_namespace UNIQUE (channel, namespace_name)
);

CREATE TABLE IF NOT EXISTS pib_customer_profile (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  perm_eid VARCHAR(10) NOT NULL,
  bank_number VARCHAR(8) NOT NULL,
  channel_indicator VARCHAR(8) DEFAULT 'N',
  customer_status VARCHAR(16) NOT NULL,
  registration_flag CHAR(1) DEFAULT 'Y',
  registration_handler VARCHAR(8) DEFAULT '8',
  suspend_start_date DATE NULL,
  suspend_end_date DATE NULL,
  internal_customer_number VARCHAR(32) DEFAULT '',
  specific_customer_indicator VARCHAR(8) DEFAULT '0',
  country_or_region_code VARCHAR(8) DEFAULT 'HK',
  segment_codes VARCHAR(32) DEFAULT '  ',
  wmc_indicator VARCHAR(8) DEFAULT 'N',
  post_reg_action_flag VARCHAR(64) DEFAULT '',
  related_flag VARCHAR(8) DEFAULT 'N',
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT uk_perm_bank UNIQUE (perm_eid, bank_number)
);

CREATE TABLE IF NOT EXISTS pib_account (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  account_id VARCHAR(32) NOT NULL,
  perm_eid VARCHAR(10) NOT NULL,
  bank_number VARCHAR(8) NOT NULL,
  product_type VARCHAR(24) NOT NULL,
  product_type_code VARCHAR(8) DEFAULT 'C',
  account_type VARCHAR(8) DEFAULT '',
  account_sub_type VARCHAR(8) DEFAULT '',
  account_portfolio_type VARCHAR(8) DEFAULT '',
  profile_account_status VARCHAR(16) NULL,
  account_status VARCHAR(24) NOT NULL,
  channel_indicator VARCHAR(8) DEFAULT 'N',
  specific_customer_indicator VARCHAR(8) DEFAULT '0',
  collateral_indicator VARCHAR(8) DEFAULT '',
  gw_indicator VARCHAR(8) DEFAULT '',
  tmd_code VARCHAR(8) DEFAULT '',
  activation_status VARCHAR(8) DEFAULT '1',
  currency CHAR(3) DEFAULT 'HKD',
  balance DECIMAL(20,2) DEFAULT 0.00,
  nickname VARCHAR(128) DEFAULT '',
  related_flag VARCHAR(8) DEFAULT 'N',
  package_code VARCHAR(32) DEFAULT '',
  group_number VARCHAR(32) DEFAULT '',
  reference_ccy_code CHAR(3) DEFAULT 'HKD',
  portfolio_id VARCHAR(32) DEFAULT '',
  transaction_authority VARCHAR(8) DEFAULT '',
  self_name_flag VARCHAR(8) DEFAULT 'Y',
  equity_flag VARCHAR(8) DEFAULT 'N',
  transfer_fee_flag VARCHAR(8) DEFAULT 'N',
  information_time_format_code VARCHAR(16) DEFAULT '',
  fi_product_description VARCHAR(64) DEFAULT '',
  display_order INT DEFAULT 0,
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT uk_account_perm UNIQUE (account_id, perm_eid)
);

CREATE TABLE IF NOT EXISTS pib_account_package (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  package_code VARCHAR(32) NOT NULL,
  perm_eid VARCHAR(10) NOT NULL,
  package_type VARCHAR(32) NOT NULL,
  package_status VARCHAR(16) NOT NULL,
  group_number VARCHAR(32) DEFAULT '',
  reference_ccy_code CHAR(3) DEFAULT 'HKD',
  payload VARCHAR(1024) DEFAULT '',
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT uk_package_perm UNIQUE (package_code, perm_eid)
);

CREATE TABLE IF NOT EXISTS pib_nickname_rule (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  group_key VARCHAR(64) NOT NULL,
  channel VARCHAR(16) NOT NULL,
  rule_template VARCHAR(128) NOT NULL,
  default_package_code VARCHAR(32) DEFAULT '',
  enabled CHAR(1) DEFAULT 'Y',
  priority INT DEFAULT 0,
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT uk_group_channel_priority UNIQUE (group_key, channel, priority)
);

CREATE TABLE IF NOT EXISTS pib_business_journal (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  request_id VARCHAR(64) NOT NULL,
  perm_eid VARCHAR(10) DEFAULT '',
  channel VARCHAR(16) NOT NULL,
  event_type VARCHAR(24) NOT NULL,
  result_status VARCHAR(24) NOT NULL,
  error_code VARCHAR(64) DEFAULT '',
  message_body VARCHAR(1024) DEFAULT '',
  duration_ms BIGINT DEFAULT 0,
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);
