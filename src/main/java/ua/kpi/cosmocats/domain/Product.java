package ua.kpi.cosmocats.domain;

import static ua.kpi.cosmocats.domain.exception.InvalidDomainObjectException.require;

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

    public Product {
        require(name != null && !name.isBlank(), "Product name must not be blank.");
        require(name.length() >= 2 && name.length() <= 100,
                "Product name must be between 2 and 100 characters long.");
        require(price != null && price.signum() > 0, "Product price must be greater than 0.");
        require(price.stripTrailingZeros().scale() <= 2, "Product price must have at most 2 decimal places.");
        require(stockQuantity != null && stockQuantity >= 0,
                "Product stock quantity must be greater than or equal to 0.");
        require(categoryId != null, "Product category id must not be null.");
    }

    public Product withId(Long newId) {
        return new Product(newId, name, description, price, stockQuantity, categoryId);
    }
}
