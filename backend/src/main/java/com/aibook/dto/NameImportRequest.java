package com.aibook.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

public record NameImportRequest(
        @NotEmpty @Size(max = 500) List<@NotNull String> names,
        boolean paths) {

    public record Result(int created, int skipped, int invalid) {}

    public static boolean invalidName(String name, int limit) {
        return name.isBlank() || name.length() > limit || name.indexOf(0) >= 0
                || name.contains("\n") || name.contains("\r");
    }
}
