package com.hrms.backend.common.dto;

public class PaginationRequestDto {

    private int page = 0;

    private int size = 10;

    public PaginationRequestDto() {
    }

    public PaginationRequestDto(int page, int size) {
        this.page = page;
        this.size = size;
    }

    public int getPage() {
        return page;
    }

    public void setPage(int page) {
        this.page = page;
    }

    public int getSize() {
        return size;
    }

    public void setSize(int size) {
        this.size = size;
    }
}