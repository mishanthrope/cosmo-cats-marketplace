package ua.kpi.cosmocats.domain;

import static ua.kpi.cosmocats.domain.exception.InvalidDomainObjectException.require;

import java.math.BigDecimal;

/**
 * A product line in a placed order, with the price fixed at checkout time.
 */
public record OrderItem(Long productId, int quantity, BigDecimal unitPrice) {

    public OrderItem {
        require(quantity > 0, "Order item quantity must be greater than 0.");
        require(unitPrice != null && unitPrice.signum() > 0, "Order item unit price must be greater than 0.");
    }

    public BigDecimal subtotal() {
        return unitPrice.multiply(BigDecimal.valueOf(quantity));
    }
}
