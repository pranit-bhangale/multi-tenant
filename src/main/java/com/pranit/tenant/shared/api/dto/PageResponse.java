package com.pranit.tenant.shared.api.dto;

import lombok.Builder;
import org.springframework.data.domain.Page;

import java.util.List;
import java.util.Objects;
import java.util.function.Function;

/**
 * Type-safe immutable pagination envelope for list endpoints.
 *
 * @param <T>           element type contained in the page
 * @param contents      immutable list of items on the current page
 * @param page          zero-based page index
 * @param size          requested page size
 * @param totalElements total matching elements across all pages
 * @param totalPages    total available pages
 * @param first         whether this is the first page
 * @param last          whether this is the last page
 */
@Builder
public record PageResponse<T>(
        List<T> contents,
        int page,
        int size,
        long totalElements,
        int totalPages,
        boolean first,
        boolean last
) {

    /**
     * Compact constructor enforcing defensive immutability of page contents.
     */
    public PageResponse {
        contents = contents == null ? List.of() : List.copyOf(contents);
    }

    /**
     * Maps a Spring Data {@link Page} of source elements into a {@link PageResponse} of target DTOs.
     *
     * @param source Spring Data page
     * @param mapper mapping function from source entity/projection to DTO
     * @param <S>    source element type
     * @param <T>    target DTO type
     * @return mapped immutable {@link PageResponse}
     */
    public static <S, T> PageResponse<T> from(final Page<S> source, final Function<? super S, ? extends T> mapper) {
        Objects.requireNonNull(source, "source page must not be null");
        Objects.requireNonNull(mapper, "mapper must not be null");
        final List<T> mapped = source.getContent()
                .stream()
                .<T>map(mapper)
                .toList();
        return PageResponse.<T>builder()
                .contents(mapped)
                .page(source.getNumber())
                .size(source.getSize())
                .totalElements(source.getTotalElements())
                .totalPages(source.getTotalPages())
                .first(source.isFirst())
                .last(source.isLast())
                .build();
    }
}
