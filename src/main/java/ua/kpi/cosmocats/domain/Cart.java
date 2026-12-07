package ua.kpi.cosmocats.domain;

import java.math.BigDecimal;
import java.util.List;

/**
 * A customer's shopping cart before checkout.
 */
public record Cart(Long id, Long customerId, List<CartItem> items) {

    public Cart {
        items = items == null ? List.of() : List.copyOf(items);
    }

    public BigDecimal total() {
        return items.stream()
                .map(CartItem::subtotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}
