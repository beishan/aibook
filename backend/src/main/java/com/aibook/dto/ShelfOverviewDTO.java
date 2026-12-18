package com.aibook.dto;

import java.util.List;
import java.util.Map;
import java.time.Instant;
import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class ShelfOverviewDTO {
    private List<BookDTO> ungroupedBooks;
    private List<ShelfGroupDTO> groups;
    private int totalBooks;
    private Map<Long, Instant> lastReadAtByBookId;
}
