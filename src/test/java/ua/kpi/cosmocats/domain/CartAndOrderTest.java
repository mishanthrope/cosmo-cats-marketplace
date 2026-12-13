package ua.kpi.cosmocats.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import ua.kpi.cosmocats.domain.exception.InvalidDomainObjectException;

class CartAndOrderTest {

    @Test
    void cartItem_subtotalIsUnitPriceTimesQuantity() {
        assertThat(new CartItem(1L, 3, new BigDecimal("2.50")).subtotal()).isEqualByComparingTo("7.50");
    }

    @Test
    void cartItem_rejectsInvalidQuantityAndPrice() {
        assertThatThrownBy(() -> new CartItem(1L, 0, BigDecimal.ONE))
                .isInstanceOf(InvalidDomainObjectException.class)
                .hasMessage("Cart item quantity must be greater than 0.");
        assertThatThrownBy(() -> new CartItem(1L, 1, null))
                .hasMessage("Cart item unit price must be greater than 0.");
        assertThatThrownBy(() -> new CartItem(1L, 1, new BigDecimal("-1")))
                .hasMessage("Cart item unit price must be greater than 0.");
    }

    @Test
    void cart_totalSumsItemSubtotals() {
        Cart cart = new Cart(1L, 10L, List.of(
                new CartItem(1L, 2, new BigDecimal("19.99")),
                new CartItem(2L, 1, new BigDecimal("7.50"))));

        assertThat(cart.total()).isEqualByComparingTo("47.48");
    }

    @Test
    void cart_withoutItemsIsEmptyAndTotalsZero() {
        Cart cart = new Cart(1L, 10L, null);

        assertThat(cart.items()).isEmpty();
        assertThat(cart.total()).isEqualByComparingTo("0");
    }

    @Test
    void cart_copiesItemsDefensively() {
        List<CartItem> items = new ArrayList<>(List.of(new CartItem(1L, 1, BigDecimal.ONE)));
        Cart cart = new Cart(1L, 10L, items);
        items.clear();

        assertThat(cart.items()).hasSize(1);
        assertThatThrownBy(() -> cart.items().clear()).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void orderItem_subtotalIsUnitPriceTimesQuantity() {
        assertThat(new OrderItem(1L, 4, new BigDecimal("4.25")).subtotal()).isEqualByComparingTo("17.00");
    }

    @Test
    void orderItem_rejectsInvalidQuantityAndPrice() {
        assertThatThrownBy(() -> new OrderItem(1L, -1, BigDecimal.ONE))
                .isInstanceOf(InvalidDomainObjectException.class)
                .hasMessage("Order item quantity must be greater than 0.");
        assertThatThrownBy(() -> new OrderItem(1L, 1, BigDecimal.ZERO))
                .hasMessage("Order item unit price must be greater than 0.");
    }

    @Test
    void order_totalSumsItemSubtotals() {
        Instant createdAt = Instant.parse("2026-01-01T00:00:00Z");
        Order order = new Order(1L, 10L, List.of(
                new OrderItem(1L, 1, new BigDecimal("89.90")),
                new OrderItem(2L, 2, new BigDecimal("4.25"))), OrderStatus.PAID, createdAt);

        assertThat(order.total()).isEqualByComparingTo("98.40");
        assertThat(order.status()).isEqualTo(OrderStatus.PAID);
        assertThat(order.createdAt()).isEqualTo(createdAt);
    }

    @Test
    void order_withoutItemsTotalsZero() {
        Order order = new Order(1L, 10L, null, OrderStatus.CREATED, Instant.now());

        assertThat(order.items()).isEmpty();
        assertThat(order.total()).isEqualByComparingTo("0");
    }
}
