package com.hrms.backend.common.util;

import com.hrms.backend.common.dto.PaginationRequestDto;
import com.hrms.backend.common.dto.PaginationResponseDto;
import com.hrms.backend.common.exception.InvalidRequestException;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class PaginationUtilsTest {
    @Test
    void defaultsAndOffset() {
        Pageable defaults = PaginationUtils.createPageable(new PaginationRequestDto(), Sort.unsorted());
        assertEquals(0, defaults.getPageNumber());
        assertEquals(10, defaults.getPageSize());
        Pageable page = PaginationUtils.createPageable(new PaginationRequestDto(2, 10), Sort.by("id"));
        assertEquals(20L, page.getOffset());
        assertEquals(Sort.by("id"), page.getSort());
    }

    @Test
    void rejectsInvalidPageAndSize() {
        assertThrows(InvalidRequestException.class, () -> PaginationUtils.createPageable(new PaginationRequestDto(-1, 10), Sort.unsorted()));
        assertThrows(InvalidRequestException.class, () -> PaginationUtils.createPageable(new PaginationRequestDto(0, 0), Sort.unsorted()));
        assertThrows(InvalidRequestException.class, () -> PaginationUtils.createPageable(new PaginationRequestDto(0, 101), Sort.unsorted()));
    }

    @Test
    void mapsPageMetadata() {
        PaginationResponseDto<String> result = PaginationUtils.toResponse(
                new PageImpl<>(List.of("a", "b"), PageRequest.of(1, 2), 5));
        assertEquals(List.of("a", "b"), result.getContent());
        assertEquals(1, result.getPage());
        assertEquals(2, result.getSize());
        assertEquals(5L, result.getTotalElements());
        assertEquals(3, result.getTotalPages());
        assertFalse(result.isFirst());
        assertFalse(result.isLast());
        assertTrue(result.isHasNext());
        assertTrue(result.isHasPrevious());
    }

    @Test
    void emptyResult() {
        PaginationResponseDto<String> result = PaginationUtils.toResponse(
                new PageImpl<>(List.<String>of(), PageRequest.of(0, 10), 0));
        assertTrue(result.getContent().isEmpty());
        assertEquals(0L, result.getTotalElements());
        assertEquals(0, result.getTotalPages());
        assertFalse(result.isHasNext());
    }

    @Test
    void escapesSearchWildcards() {
        assertEquals("%emp!_01!%!!%", PaginationSearchUtils.containsPattern(" EMP_01%! "));
        assertEquals("%%", PaginationSearchUtils.containsPattern(null));
    }
}
