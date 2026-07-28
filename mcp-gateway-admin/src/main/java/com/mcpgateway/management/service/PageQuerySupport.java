package com.mcpgateway.management.service;

/**
 * 分页查询参数的清洗工具：页码/页大小兜底、空白搜索串归一化为 null
 * （与 Repository 中 "null 时不过滤" 的 SQL 语义配合）。
 */
final class PageQuerySupport {

    /** 缺省页码（第 1 页）。 */
    static final long DEFAULT_CURRENT = 1L;
    /** 缺省页大小。 */
    static final long DEFAULT_SIZE = 10L;
    /** 单页最大条数，防止恶意的超大分页拖垮查询。 */
    static final long MAX_SIZE = 500L;

    private PageQuerySupport() {
    }

    /** 页码小于 1 时回退为第 1 页。 */
    static long sanitizeCurrent(long current) {
        return current < 1 ? DEFAULT_CURRENT : current;
    }

    /** 页大小非法时回退为缺省值，并限制上限。 */
    static long sanitizeSize(long size) {
        if (size < 1) {
            return DEFAULT_SIZE;
        }
        return Math.min(size, MAX_SIZE);
    }

    /** 由页码与页大小计算 OFFSET（current 从 1 开始）。 */
    static long offset(long current, long size) {
        return (current - 1) * size;
    }

    /** 空串/空白搜索条件归一化为 null，表示不过滤。 */
    static String normalize(String value) {
        return (value == null || value.isBlank()) ? null : value.trim();
    }
}
