package ua.kpi.cosmocats.domain;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/**
 * An order placed from a cart.
 */
public record Order(Long id, Long customerId, List<OrderItem> items, OrderStatus status, Instant createdAt) {

    public Order {
        items = items == null ? List.of() : List.copyOf(items);
    }

    public BigDecimal total() {
        return items.stream()
                .map(OrderItem::subtotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}
