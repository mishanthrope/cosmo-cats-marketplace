package ua.kpi.cosmocats.web.dto;

import java.util.List;

/**
 * Paged envelope returned by GET /api/products.
 */
public record ProductPageDto(List<ProductDto> content, int page, int size, long totalElements) {
}
