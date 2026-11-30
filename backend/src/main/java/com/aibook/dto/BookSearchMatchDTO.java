package com.aibook.dto;

import java.util.List;

/** Retrieval sources and a plain-text description excerpt for a hybrid search result. */
public record BookSearchMatchDTO(boolean exact, boolean keyword, boolean semantic,
                                 List<String> keywordFields, String descriptionExcerpt) {}
