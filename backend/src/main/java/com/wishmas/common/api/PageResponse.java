package com.wishmas.common.api;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;
import java.util.function.Function;
import org.springframework.data.domain.Page;

/**
 * Stable pagination envelope for collection endpoints.
 *
 * <p>Spring's {@link Page} is not serialized directly because its JSON shape is an
 * implementation detail that has changed between versions.
 */
@Schema(name = "PageResponse", description = "A page of results")
public record PageResponse<T>(
        List<T> items,
        @Schema(description = "Zero-based page index") int page,
        int size,
        long totalItems,
        int totalPages,
        boolean hasNext) {

    public static <T> PageResponse<T> from(Page<T> page) {
        return new PageResponse<>(
                page.getContent(),
                page.getNumber(),
                page.getSize(),
                page.getTotalElements(),
                page.getTotalPages(),
                page.hasNext());
    }

    public static <E, T> PageResponse<T> from(Page<E> page, Function<? super E, ? extends T> mapper) {
        return from(page.map(mapper));
    }
}
