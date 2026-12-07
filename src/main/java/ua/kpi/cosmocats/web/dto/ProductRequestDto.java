package ua.kpi.cosmocats.web.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

/**
 * Body of POST /api/products and PUT /api/products/{id}.
 * Constraints here must stay in sync with ProductRequest in cosmo-cats-api.yml.
 */
public record ProductRequestDto(

        @NotBlank(message = "must not be blank")
        @Size(min = 2, max = 100, message = "must be between 2 and 100 characters long")
        String name,

        @Size(max = 1000, message = "must be at most 1000 characters long")
        String description,

        @NotNull(message = "must not be null")
        @DecimalMin(value = "0", inclusive = false, message = "must be greater than 0")
        @DecimalMax(value = "1000000", message = "must be at most 1000000")
        @Digits(integer = 7, fraction = 2, message = "must have at most 2 decimal places")
        BigDecimal price,

        @NotNull(message = "must not be null")
        @PositiveOrZero(message = "must be greater than or equal to 0")
        @Max(value = 1_000_000, message = "must be at most 1000000")
        Integer stockQuantity,

        @NotNull(message = "must not be null")
        @Positive(message = "must be greater than 0")
        Long categoryId) {

    /** Trims the name before bean validation runs, so the length rules apply to the stored value. */
    public ProductRequestDto {
        name = name == null ? null : name.strip();
    }
}
