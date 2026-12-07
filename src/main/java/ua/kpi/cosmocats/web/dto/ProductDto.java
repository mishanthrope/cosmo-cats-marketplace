package ua.kpi.cosmocats.web.dto;

import java.math.BigDecimal;

/**
 * Product as returned by the API.
 */
public record ProductDto(
        Long id,
        String name,
        String description,
        BigDecimal price,
        Integer stockQuantity,
        Long categoryId) {
}
