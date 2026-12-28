package com.afico.infrastructure.adapter.in.web.dto;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;

import java.util.List;
import java.util.function.Function;

/** Listados paginados: el cuerpo es el arreglo y el total viaja en X-Total-Count. */
public final class PagedResponse {

    public static final String TOTAL_HEADER = "X-Total-Count";
    private static final int MAX_SIZE = 200;

    private PagedResponse() {
    }

    public static Pageable pageable(int page, int size, Sort sort) {
        return PageRequest.of(Math.max(0, page), Math.max(1, Math.min(size, MAX_SIZE)), sort);
    }

    public static <E, V> ResponseEntity<List<V>> of(Page<E> page, Function<E, V> mapper) {
        return ResponseEntity.ok()
                .header(TOTAL_HEADER, String.valueOf(page.getTotalElements()))
                .body(page.map(mapper).getContent());
    }
}
