package ua.kpi.cosmocats.service;

import java.util.List;

/**
 * One page of results, independent of the web layer.
 */
public record PageResult<T>(List<T> content, int page, int size, long totalElements) {

    public PageResult {
        content = List.copyOf(content);
    }
}
