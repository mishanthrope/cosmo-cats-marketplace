package ua.kpi.cosmocats.domain;

import java.math.BigDecimal;

/**
 * A product line in a placed order, with the price fixed at checkout time.
 */
public record OrderItem(Long productId, int quantity, BigDecimal unitPrice) {

    public BigDecimal subtotal() {
        return unitPrice.multiply(BigDecimal.valueOf(quantity));
    }
}
