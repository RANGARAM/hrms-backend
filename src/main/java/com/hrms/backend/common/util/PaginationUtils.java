package com.hrms.backend.common.util;

import com.hrms.backend.common.dto.PaginationRequestDto;
import com.hrms.backend.common.dto.PaginationResponseDto;
import com.hrms.backend.common.exception.InvalidRequestException;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

public final class PaginationUtils {

    private static final int MAX_PAGE_SIZE = 100;

    private PaginationUtils() {
    }

    public static Pageable createPageable(
            PaginationRequestDto request,
            Sort sort
    ) {

        if (request.getPage() < 0) {
            throw new InvalidRequestException(
                    "Page number cannot be negative."
            );
        }

        if (request.getSize() < 1
                || request.getSize() > MAX_PAGE_SIZE) {

            throw new InvalidRequestException(
                    "Page size must be between 1 and 100."
            );
        }

        return PageRequest.of(
                request.getPage(),
                request.getSize(),
                sort
        );
    }

    public static <T> PaginationResponseDto<T> toResponse(
            Page<T> result
    ) {

        return new PaginationResponseDto<>(
                result.getContent(),
                result.getNumber(),
                result.getSize(),
                result.getTotalElements(),
                result.getTotalPages(),
                result.isFirst(),
                result.isLast(),
                result.hasNext(),
                result.hasPrevious()
        );
    }
}