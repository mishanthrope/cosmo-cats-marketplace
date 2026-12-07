package ua.kpi.cosmocats.domain;

import java.math.BigDecimal;

/**
 * A product line in a cart: which product, how many, and at what unit price.
 */
public record CartItem(Long productId, int quantity, BigDecimal unitPrice) {

    public BigDecimal subtotal() {
        return unitPrice.multiply(BigDecimal.valueOf(quantity));
    }
}
