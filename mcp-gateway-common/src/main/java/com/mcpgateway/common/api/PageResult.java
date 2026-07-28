package com.mcpgateway.common.api;

import java.util.List;

/**
 * Pagination payload aligned with the Soybean Admin frontend contract:
 * {@code { records, current, size, total }}.
 * <p>
 * Wrapped in {@link ApiResponse} as {@code data} for paged list endpoints,
 * e.g. {@code GET /manage/tools?current=1&size=10}.
 *
 * @param records current page records
 * @param current current page number, 1-based
 * @param size    page size
 * @param total   total record count matching the query
 * @param <T>     record type
 */
public record PageResult<T>(List<T> records, long current, long size, long total) {

    /**
     * Creates a page result.
     *
     * @param records current page records
     * @param current current page number, 1-based
     * @param size    page size
     * @param total   total record count
     * @param <T>     record type
     * @return page result
     */
    public static <T> PageResult<T> of(List<T> records, long current, long size, long total) {
        return new PageResult<>(records, current, size, total);
    }
}
