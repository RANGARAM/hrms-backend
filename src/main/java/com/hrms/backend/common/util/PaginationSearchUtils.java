package com.hrms.backend.common.util;

import java.util.Locale;

public final class PaginationSearchUtils {
    private PaginationSearchUtils() {}

    public static String containsPattern(String search) {
        String normalized = search == null ? "" : search.trim().toLowerCase(Locale.ROOT);
        return "%" + normalized.replace("!", "!!").replace("%", "!%")
                .replace("_", "!_") + "%";
    }
}
