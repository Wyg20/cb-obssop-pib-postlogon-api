-- H2 MySQL-mode test seed mirroring sql/pib-data.sql
INSERT INTO pib_channel_bank_mapping (channel, bank_number, namespace_name, enabled) VALUES
  ('HBAP', '0004', 'HBAP', 'Y'),
  ('AMH',  '0004', 'HBAP', 'Y'),
  ('HASE', '0024', 'HASE', 'Y');

INSERT INTO pib_customer_profile
  (perm_eid, bank_number, channel_indicator, customer_status, registration_flag, registration_handler,
   suspend_start_date, suspend_end_date, internal_customer_number, specific_customer_indicator,
   country_or_region_code, segment_codes, wmc_indicator, post_reg_action_flag, related_flag) VALUES
  ('E100000001', '0004', 'N', 'R', 'Y', '8', NULL, NULL, '', '1', 'HK', '  ', 'Y', 'VERIFY_CONTACT', 'N'),
  ('E100000002', '0024', 'N', 'R', 'Y', '8', NULL, NULL, 'INT0000002', '1', 'HK', '  ', 'Y', '', 'Y'),
  ('E100000003', '0004', 'N', 'D', 'Y', '8', NULL, NULL, '', '0', 'HK', '  ', 'N', '', 'N'),
  ('E100000003', '0024', 'N', 'D', 'Y', '8', NULL, NULL, 'INT0000003', '0', 'HK', '  ', 'N', '', 'N'),
  ('E100000004', '0004', 'N', 'R', 'Y', '8', '2020-01-01', '2099-12-31', '', '0', 'HK', '  ', 'N', '', 'N'),
  ('E100000004', '0024', 'N', 'R', 'Y', '8', '2020-01-01', '2099-12-31', 'INT0000004', '0', 'HK', '  ', 'N', '', 'N'),
  ('E100000006', '0004', 'N', 'R', 'Y', '8', NULL, NULL, '', '0', 'HK', '  ', 'N', '', 'N'),
  ('E100000007', '0024', 'N', 'R', 'Y', '8', NULL, NULL, 'INT0000007', '1', 'HK', '  ', 'Y', 'COMPLETE_KYC', 'Y');

INSERT INTO pib_account
  (account_id, perm_eid, bank_number, product_type, product_type_code, account_type, account_sub_type,
   account_portfolio_type, profile_account_status, account_status, channel_indicator,
   specific_customer_indicator, collateral_indicator, gw_indicator, tmd_code, activation_status,
   currency, balance, nickname, related_flag, package_code, group_number, reference_ccy_code,
   information_time_format_code, fi_product_description, display_order) VALUES
  ('E1DEP001',  'E100000001', '0004', 'DEPOSIT',         'C', 'C',  '', '', NULL, 'ACTIVE',  'N', '1', '',  '', '', '1', 'HKD', 12500.50,  'Everyday Savings',   'N', 'PKG_E1', '', 'HKD', '', '', 10),
  ('E1DEP002',  'E100000001', '0004', 'DEPOSIT',         'F', 'F',  '', '', NULL, 'ACTIVE',  'N', '1', '',  'G', '', '1', 'USD',  9200.00,  'USD Savings',        'N', 'PKG_E1', '', 'HKD', '', '', 11),
  ('E1DEP003',  'E100000001', '0004', 'DEPOSIT',         'C', 'C',  '', '', NULL, 'ACTIVE',  'N', '1', 'MF', '', '', '1', 'CNY',  3300.00,  'CNY Savings',        'N', 'PKG_E1', '', 'HKD', '', '', 12),
  ('E1DORM001', 'E100000001', '0004', 'DEPOSIT',         'C', 'C',  '', '', NULL, 'DORMANT', 'N', '1', '',  '', '', '1', 'HKD',   100.00,  'Dormant Savings',    'N', 'PKG_E1', '', 'HKD', '', '', 13),
  ('E1PAS001',  'E100000001', '0004', 'PASSBOOK',        'P', 'P',  '', '', NULL, 'ACTIVE',  'N', '1', '',  '', '', '1', 'HKD',  2100.00,  'Passbook Savings',   'N', 'PKG_E1', '', 'HKD', '', '', 14),
  ('E1TMD001',  'E100000001', '0004', 'TIME_DEPOSIT',    'T', 'T',  '', '', NULL, 'ACTIVE',  'N', '1', '',  '', 'S', '1', 'HKD',  50000.00, 'Time Deposit',       'N', 'PKG_E1', '', 'HKD', '', '', 15),
  ('E1INV001',  'E100000001', '0004', 'INVESTMENT',      'R', 'R',  '', '', NULL, 'ACTIVE',  'N', '1', '',  '', '', '1', 'HKD',  68000.00, 'Equity Portfolio',   'N', 'PKG_E1', '', 'HKD', 'T01', 'EQUITY', 20),
  ('E1PKG001',  'E100000001', '0004', 'ACCOUNT_PACKAGE', 'A', 'A',  '', '', NULL, 'ACTIVE',  'N', '1', '',  '', '', '1', 'HKD',      0.00, 'Integrated Package', 'N', 'PKG_E1', 'G001', 'HKD', '', '', 30),
  ('E1MCY001',  'E100000001', '0004', 'MULTI_CURRENCY',  'M', 'M',  '', '', NULL, 'ACTIVE',  'N', '1', '',  '', '', '1', 'USD',  15000.00, 'Multi-Currency Hub', 'N', 'PKG_E1', '', 'HKD', '', '', 40),
  ('E1GLD001',  'E100000001', '0004', 'GOLD',            'W', 'W',  '', '', NULL, 'ACTIVE',  'N', '1', '',  '', '', '1', 'HKD',  24000.00, 'Gold Account',       'N', 'PKG_E1', '', 'HKD', '', '', 50),
  ('E1LOAN001', 'E100000001', '0004', 'LOAN',            'L', 'L',  '', '', NULL, 'ACTIVE',  'N', '1', '',  '', '', '1', 'HKD', 120000.00, 'Personal Loan',      'N', 'PKG_E1', '', 'HKD', '', '', 60),
  ('E1INV999',  'E100000001', '0004', 'INVESTMENT',      'R', 'R',  '', '', 'CLOSED', 'BLOCKED', 'N', '1', '', '', '', '1', 'HKD', 0.00, 'Blocked Portfolio', 'N', 'PKG_E1', '', 'HKD', '', '', 98),
  ('E1DEP999',  'E100000001', '0004', 'DEPOSIT',         'C', 'C',  '', '', 'CLOSED', 'CLOSED',  'N', '1', '', '', '', '1', 'HKD', 0.00, 'Closed Savings',    'N', 'PKG_E1', '', 'HKD', '', '', 99),

  ('E2PB001',  'E100000002', '0024', 'PRIVATE_BANK', 'Q', 'Q', '', '', NULL, 'ACTIVE', 'N', '1', '', '', '', '1', 'USD', 880000.00, 'XXXXXXXXXXXXXXXXXXWM-Private', 'Y', 'PKG_E2', '', 'USD', '', '', 10),
  ('E2DEP001', 'E100000002', '0024', 'DEPOSIT',      'C', 'C', '', '', NULL, 'ACTIVE', 'N', '1', '', '', '', '1', 'HKD',  56000.00, 'YYYYYYYYYYYYYYYYYYSS-Other',   'Y', 'PKG_E2', '', 'USD', '', '', 20),
  ('E2INV382', 'E100000002', '0024', 'INVESTMENT',   'R', 'R', '', '', NULL, 'ACTIVE', 'N', '1', '', '', '', '1', 'USD', 210000.00, 'YYYYYYYYYYYYYYYYYYSS-382',     'Y', 'PKG_E2', '', 'USD', 'T02', 'BOND', 30),
  ('E2PKG001', 'E100000002', '0024', 'ACCOUNT_PACKAGE', 'A', 'A', '', '', NULL, 'ACTIVE', 'N', '1', '', '', '', '1', 'HKD', 0.00, 'HASE Package', 'Y', 'PKG_E2', '', 'USD', '', '', 40),
  ('E2PB999',  'E100000002', '0024', 'PRIVATE_BANK', 'Q', 'Q', '', '', 'CLOSED', 'CLOSED', 'N', '1', '', '', '', '1', 'USD', 0.00, 'Closed Private', 'Y', 'PKG_E2', '', 'USD', '', '', 99),

  ('E5ORPH001', 'E100000005', '0004', 'DEPOSIT', 'C', 'C', '', '', NULL, 'ACTIVE', 'N', '1', '', '', '', '1', 'HKD', 10.00, 'Orphan Account', 'N', '', '', 'HKD', '', '', 10),

  ('E6DEP001', 'E100000006', '0004', 'DEPOSIT', 'C', 'C', '', '', NULL, 'ACTIVE', 'N', '1', '', '', '', '1', 'HKD', 5000.00, 'Missing Package Deposit', 'N', 'MISSING_E6', '', 'HKD', '', '', 10),
  ('E6DEP002', 'E100000006', '0004', 'DEPOSIT', 'F', 'F', '', '', NULL, 'ACTIVE', 'N', '1', '', '', '', '1', 'USD', 7000.00, 'Error Package Deposit',   'N', 'FAIL_E6',    '', 'HKD', '', '', 11),
  ('E6DEP003', 'E100000006', '0004', 'DEPOSIT', 'C', 'C', '', '', NULL, 'ACTIVE', 'N', '1', '', '', '', '1', 'HKD', 8000.00, 'Healthy Deposit',         'N', 'PKG_E6_OK',  '', 'HKD', '', '', 12);

INSERT INTO pib_account_package
  (package_code, perm_eid, package_type, package_status, group_number, reference_ccy_code, payload) VALUES
  ('PKG_E1',    'E100000001', 'B_MAIN',  'ACTIVE', 'G001', 'HKD', '{"tier":"E1"}'),
  ('PKG_E2',    'E100000002', 'PRIVATE', 'ACTIVE', 'G002', 'USD', '{"tier":"E2"}'),
  ('PKG_E6_OK', 'E100000006', 'B_MAIN',  'ACTIVE', 'G006', 'HKD', '{"tier":"E6"}'),
  ('FAIL_E6',   'E100000006', 'B_MAIN',  'ERROR',  '',     'HKD', '{"error":"UNAVAILABLE"}');

INSERT INTO pib_nickname_rule
  (group_key, channel, rule_template, default_package_code, enabled, priority) VALUES
  ('E100000001_HBAP', 'HBAP', 'deposit.default',    'PKG_DEFAULT', 'Y', 10),
  ('E100000001_HBAP', 'HBAP', 'investment.default', 'PKG_DEFAULT', 'Y', 20),
  ('E100000002_HASE', 'HASE', 'private.default',    'PKG_E2',      'Y', 10),
  ('E100000002_HASE', 'HASE', 'deposit.default',    'PKG_DEFAULT', 'Y', 20),
  ('E100000006_HBAP', 'HBAP', 'deposit.default',    'PKG_E6_OK',   'Y', 10);

INSERT INTO pib_account
  (account_id, perm_eid, bank_number, product_type, product_type_code, account_type,
   profile_account_status, account_status, channel_indicator, specific_customer_indicator,
   currency, balance, nickname, related_flag, package_code, display_order)
WITH RECURSIVE seq(n) AS (
  SELECT 1
  UNION ALL SELECT n + 1 FROM seq WHERE n < 205
)
SELECT CONCAT('E7D', LPAD(CAST(n AS VARCHAR(4)), 4, '0')), 'E100000007', '0024',
       'DEPOSIT', 'C', 'C', NULL, 'ACTIVE', 'N', '1',
       CASE MOD(n, 3) WHEN 0 THEN 'HKD' WHEN 1 THEN 'USD' ELSE 'CNY' END,
       ROUND(1000 + n * 123.45, 2), CONCAT('Saving ', n), 'N', '', n
FROM seq;
