package com.pipemend.pipeline.ingestion;

import java.util.List;

/** The paginated response shared by the lists of docs/06 B. */
public record PageResponse<T>(List<T> content, int page, int size, long totalElements, long totalPages) {

    private static final int MAX_SIZE = 200;

    /** docs/06 B: above the maximum is an error, never a silently smaller page. */
    public static void check(int page, int size) {
        if (page < 0) {
            throw new InvalidQueryParameterException("The parameter 'page' must be 0 or greater.");
        }
        if (size < 1 || size > MAX_SIZE) {
            throw new InvalidQueryParameterException("The parameter 'size' must be between 1 and " + MAX_SIZE + ".");
        }
    }

    public static <T> PageResponse<T> of(List<T> content, int page, int size, long total) {
        return new PageResponse<>(content, page, size, total, (total + size - 1) / size);
    }
}
