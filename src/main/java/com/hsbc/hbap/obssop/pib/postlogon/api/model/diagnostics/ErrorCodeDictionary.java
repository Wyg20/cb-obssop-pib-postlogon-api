package com.hsbc.hbap.obssop.pib.postlogon.api.model.diagnostics;

import com.hsbc.hbap.obssop.pib.postlogon.api.exception.ChannelErrorCode;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Component;

/**
 * Static single source of truth for the 22 addendum 5.1 matrix rows. Rows are kept
 * channel-split (no de-duplication), never queried from the database, and every entry has
 * a non-blank reason and suggestion. BRC uses ChannelErrorCode's first-9-chars rule.
 */
@Component
public class ErrorCodeDictionary {

    private static final List<ErrorCodeEntry> ENTRIES = buildEntries();

    public List<ErrorCodeEntry> all() {
        return ENTRIES;
    }

    /** Exact, case-sensitive lookup after trim; returns an empty list when not found. */
    public List<ErrorCodeEntry> byCode(String code) {
        if (code == null) {
            return List.of();
        }
        String needle = code.trim();
        List<ErrorCodeEntry> matches = new ArrayList<>();
        for (ErrorCodeEntry entry : ENTRIES) {
            if (entry.internalCode().equals(needle)) {
                matches.add(entry);
            }
        }
        return List.copyOf(matches);
    }

    public int size() {
        return ENTRIES.size();
    }

    private static List<ErrorCodeEntry> buildEntries() {
        List<ErrorCodeEntry> rows = new ArrayList<>();
        // PBE5028 x4
        rows.add(row("CUSTOMER_NOT_FOUND", "PBE5028", "003", "003", 404, 404,
                "客户档案不存在或未完成注册，(perm_eid, bank_number) 组合未命中 pib_customer_profile。",
                "核对 (perm_eid, bank_number) 与渠道映射（HBAP/AMH=0004、HASE=0024）；"
                        + "使用 POST /api/scenarios/provision 造数，或先创建 customer-profile。"));
        rows.add(row("CUSTOMER_NOT_FOUND（AMH）", "PBE5028", "003", null, 404, null,
                "AMH 渠道下按 0004 银行号未命中客户档案。",
                "确认 AMH 归 HBAP 组且 nameSpaceName=HBAP，核对档案 bank_number=0004 或重新造数。"));
        rows.add(row("CUSTOMER_NOT_FOUND（HASE）", "PBE5028", null, "003", null, 404,
                "HASE 渠道下按 0024 银行号未命中客户档案。",
                "确认 HASE 头族与 nameSpaceName=HASE，核对档案 bank_number=0024 或重新造数。"));
        rows.add(row("CUSTOMER_NOT_FOUND（HTTP）", "PBE5028", "003", "003", 404, 404,
                "双渠道矩阵中档案缺失导致 404 响应。",
                "按双渠道矩阵核对 BRC 与内部码；用 provision 场景卡重新生成完整客户链路。"));
        // PBE5130 x3
        rows.add(row("INVALID_DATA", "PBE5130", "463", "8L0", 400, 500,
                "业务数据格式或日期非法，AMH 返回 400、HASE 返回 500。",
                "核对 0000-00-00 全零日期归一为 NULL、日期区间与字段类型/长度。"));
        rows.add(row("INVALID_DATA（AMH）", "PBE5130", "463", null, 400, null,
                "AMH 渠道参数或数据错误。",
                "按 addendum 3.1 六步顺序核对 HBAP 头族与请求体字段类型。"));
        rows.add(row("INVALID_DATA（HASE）", "PBE5130", null, "8L0", null, 500,
                "HASE 渠道数据错误。",
                "核对 HASE 头族、日期格式与字段长度；查看服务端日志（不回显 SQL）。"));
        // PBE5813 x3
        rows.add(row("DATABASE_ERROR", "PBE5813", "0B6", "8L1", 500, 500,
                "数据库访问异常（连接、DDL 或唯一键约束）。",
                "检查数据库连接、DDL 与唯一键定义；查看服务端日志，不回显 SQL。"));
        rows.add(row("DATABASE_ERROR（AMH）", "PBE5813", "0B6", null, 500, null,
                "AMH 映射下的数据库异常。",
                "检查 AMH 侧数据访问路径与连接池状态；查看服务端日志定位。"));
        rows.add(row("DATABASE_ERROR（HASE）", "PBE5813", null, "8L1", null, 500,
                "HASE 映射下的数据库异常。",
                "检查 HASE 侧数据访问路径与连接池状态；查看服务端日志定位。"));
        // PBE5884 x3
        rows.add(row("CUSTOMER_DELETED", "PBE5884", "300", "300", 200, 201,
                "客户档案已注销（customer_status=D），AMH 返回 inactive、HASE 返回 warning。",
                "将 customer_status 恢复为 R，或换用有效档案演示。"));
        rows.add(row("CUSTOMER_DELETED（AMH）", "PBE5884", "300", null, 200, null,
                "AMH 渠道的注销档案，非阻断。",
                "用表浏览器 PUT 将 customer_status 改回 R，或另选客户。"));
        rows.add(row("CUSTOMER_DELETED（HASE）", "PBE5884", null, "300", null, 201,
                "HASE 渠道的注销档案进入警告列表。",
                "用表浏览器 PUT 恢复 customer_status=R 后重试登录。"));
        // PBE5809 x3
        rows.add(row("CUSTOMER_SUSPENDED", "PBE5809", "300", "300", 200, 201,
                "客户档案停用，suspend_start_date/end_date 命中当前日期区间。",
                "核对 suspend_start_date 与 suspend_end_date，或清空日期区间。"));
        rows.add(row("CUSTOMER_SUSPENDED（AMH）", "PBE5809", "300", null, 200, null,
                "AMH 渠道的停用档案，非阻断。",
                "核对暂停区间；必要时用 PUT 将两个日期置为 NULL。"));
        rows.add(row("CUSTOMER_SUSPENDED（HASE）", "PBE5809", null, "300", null, 201,
                "HASE 渠道的停用档案进入警告列表。",
                "核对暂停区间；必要时用 PUT 将两个日期置为 NULL。"));
        // PBE5811 x3
        rows.add(row("CUSTOMER_ACCOUNT_ERROR", "PBE5811", "839", "8L4", 404, 404,
                "无适用账户或 MPF 拒绝后账户列表为空。",
                "检查 profile_account_status 为空、account_status=ACTIVE、有效账户数 [5,17]；"
                        + "或使用 POST /api/scenarios/provision 造数。"));
        rows.add(row("CUSTOMER_ACCOUNT_ERROR（AMH）", "PBE5811", "839", null, 404, null,
                "AMH 映射下账户为空。",
                "检查 AMH 侧账户过滤条件与产品分支，或重新 provision 场景。"));
        rows.add(row("CUSTOMER_ACCOUNT_ERROR（HASE）", "PBE5811", null, "8L4", null, 404,
                "HASE 映射下账户为空。",
                "检查 HASE 侧账户过滤条件与产品分支，或重新 provision 场景。"));
        // Single-row codes
        rows.add(row("请求参数错误（HBAP/AMH）", "HBAP_RQ400", null, null, 400, null,
                "Header/body 校验失败（HBAP/AMH 组）。",
                "按 addendum 3.1 六步顺序核对 HBAP 头族与 nameSpaceName=HBAP。"));
        rows.add(row("请求参数错误（HASE）", "HASE_CBI400", null, null, null, 400,
                "Header/body 校验失败（HASE 组）。",
                "核对 HASE 头族与 Session-Correlation-Id <=128。"));
        rows.add(row("未分类异常", "GENERAL_UNCLASSIFIED_EXCEPTION",
                "HBAP-INTERNAL-ERROR", "HASE-INTERNAL-ERROR", 500, 500,
                "兜底未分类异常，异步流水使用该码。",
                "查看服务端日志；TLR 使用 brc 前 9 字符定位链路。"));
        return List.copyOf(rows);
    }

    private static ErrorCodeEntry row(String logicalError, String internalCode,
                                      String amhMapping, String haseMapping,
                                      Integer amhHttp, Integer haseHttp,
                                      String reason, String suggestion) {
        String messageId = amhMapping != null ? amhMapping
                : (haseMapping != null ? haseMapping : "");
        String brc = ChannelErrorCode.INTERNAL_ERROR.brc(internalCode, messageId);
        return new ErrorCodeEntry(logicalError, internalCode, amhMapping, haseMapping,
                amhHttp, haseHttp, brc, reason, suggestion);
    }
}
