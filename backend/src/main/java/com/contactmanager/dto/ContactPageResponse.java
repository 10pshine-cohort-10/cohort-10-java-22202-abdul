package com.contactmanager.dto;

import java.util.List;

public record ContactPageResponse(
        List<ContactResponse> content,
        int currentPage,
        int pageSize,
        long totalElements,
        int totalPages,
        boolean first,
        boolean last
) {
}
