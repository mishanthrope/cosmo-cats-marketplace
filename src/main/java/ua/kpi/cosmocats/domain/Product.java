package ua.kpi.cosmocats.domain;

import java.math.BigDecimal;

/**
 * A product sold on the Cosmo Cats intergalactic marketplace.
 */
public record Product(
        Long id,
        String name,
        String description,
        BigDecimal price,
        Integer stockQuantity,
        Long categoryId) {

    public Product withId(Long newId) {
        return new Product(newId, name, description, price, stockQuantity, categoryId);
    }
}
