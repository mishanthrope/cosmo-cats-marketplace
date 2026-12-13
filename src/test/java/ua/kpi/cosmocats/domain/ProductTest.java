package ua.kpi.cosmocats.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import ua.kpi.cosmocats.domain.exception.InvalidDomainObjectException;

class ProductTest {

    private static final BigDecimal PRICE = new BigDecimal("7.50");

    @Test
    void createsValidProduct() {
        Product product = new Product(1L, "Catnip", "desc", PRICE, 0, 2L);

        assertThat(product.name()).isEqualTo("Catnip");
        assertThat(product.stockQuantity()).isZero();
    }

    @Test
    void acceptsPriceWithTrailingZerosBeyondTwoDecimals() {
        assertThat(new Product(null, "Catnip", null, new BigDecimal("7.5000"), 1, 1L).price())
                .isEqualByComparingTo("7.5");
    }

    @Test
    void withId_returnsCopyWithNewId() {
        Product original = new Product(null, "Catnip", "desc", PRICE, 3, 2L);

        Product copy = original.withId(9L);

        assertThat(copy).isEqualTo(new Product(9L, "Catnip", "desc", PRICE, 3, 2L));
        assertThat(original.id()).isNull();
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   "})
    void rejectsBlankName(String name) {
        assertThatThrownBy(() -> new Product(null, name, null, PRICE, 1, 1L))
                .isInstanceOf(InvalidDomainObjectException.class)
                .hasMessage("Product name must not be blank.");
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 101})
    void rejectsNameOfWrongLength(int length) {
        assertThatThrownBy(() -> new Product(null, "x".repeat(length), null, PRICE, 1, 1L))
                .isInstanceOf(InvalidDomainObjectException.class)
                .hasMessage("Product name must be between 2 and 100 characters long.");
    }

    @Test
    void rejectsMissingOrNonPositivePrice() {
        assertThatThrownBy(() -> new Product(null, "Catnip", null, null, 1, 1L))
                .hasMessage("Product price must be greater than 0.");
        assertThatThrownBy(() -> new Product(null, "Catnip", null, BigDecimal.ZERO, 1, 1L))
                .hasMessage("Product price must be greater than 0.");
    }

    @Test
    void rejectsPriceWithMoreThanTwoDecimals() {
        assertThatThrownBy(() -> new Product(null, "Catnip", null, new BigDecimal("1.001"), 1, 1L))
                .isInstanceOf(InvalidDomainObjectException.class)
                .hasMessage("Product price must have at most 2 decimal places.");
    }

    @Test
    void rejectsMissingOrNegativeStock() {
        assertThatThrownBy(() -> new Product(null, "Catnip", null, PRICE, null, 1L))
                .hasMessage("Product stock quantity must be greater than or equal to 0.");
        assertThatThrownBy(() -> new Product(null, "Catnip", null, PRICE, -1, 1L))
                .hasMessage("Product stock quantity must be greater than or equal to 0.");
    }

    @Test
    void rejectsMissingCategory() {
        assertThatThrownBy(() -> new Product(null, "Catnip", null, PRICE, 1, null))
                .isInstanceOf(InvalidDomainObjectException.class)
                .hasMessage("Product category id must not be null.");
    }
}
