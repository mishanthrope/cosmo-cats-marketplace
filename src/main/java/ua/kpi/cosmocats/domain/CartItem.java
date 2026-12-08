package ua.kpi.cosmocats.domain;

import static ua.kpi.cosmocats.domain.exception.InvalidDomainObjectException.require;

import java.math.BigDecimal;

/**
 * A product line in a cart: which product, how many, and at what unit price.
 */
public record CartItem(Long productId, int quantity, BigDecimal unitPrice) {

    public CartItem {
        require(quantity > 0, "Cart item quantity must be greater than 0.");
        require(unitPrice != null && unitPrice.signum() > 0, "Cart item unit price must be greater than 0.");
    }

    public BigDecimal subtotal() {
        return unitPrice.multiply(BigDecimal.valueOf(quantity));
    }
}
