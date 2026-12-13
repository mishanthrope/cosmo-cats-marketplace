package ua.kpi.cosmocats.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import ua.kpi.cosmocats.domain.Product;

class InMemoryProductRepositoryTest {

    private final InMemoryProductRepository repository = new InMemoryProductRepository();

    private static Product product(Long id, String name) {
        return new Product(id, name, null, new BigDecimal("1.00"), 1, 1L);
    }

    @Test
    void startsWithFiveMockProductsWithSequentialIds() {
        assertThat(repository.findAll()).extracting(Product::id).containsExactlyInAnyOrder(1L, 2L, 3L, 4L, 5L);
        assertThat(repository.findById(1L)).get().extracting(Product::name).isEqualTo("Anti-gravity Yarn Ball");
    }

    @Test
    void findById_returnsEmptyForUnknownId() {
        assertThat(repository.findById(999L)).isEmpty();
    }

    @Test
    void save_assignsNextIdToNewProduct() {
        Product saved = repository.save(product(null, "Comet Bed"));

        assertThat(saved.id()).isEqualTo(6L);
        assertThat(repository.findById(6L)).contains(saved);
        assertThat(repository.findAll()).hasSize(6);
    }

    @Test
    void save_replacesProductWithExistingId() {
        Product saved = repository.save(product(2L, "Renamed Catnip"));

        assertThat(saved.id()).isEqualTo(2L);
        assertThat(repository.findById(2L)).get().extracting(Product::name).isEqualTo("Renamed Catnip");
        assertThat(repository.findAll()).hasSize(5);
    }

    @Test
    void existsById_reflectsStoredProducts() {
        assertThat(repository.existsById(3L)).isTrue();
        assertThat(repository.existsById(999L)).isFalse();
    }

    @Test
    void deleteById_removesProduct() {
        repository.deleteById(3L);

        assertThat(repository.existsById(3L)).isFalse();
        assertThat(repository.findAll()).hasSize(4);
    }

    @Test
    void findAll_returnsUnmodifiableSnapshot() {
        var snapshot = repository.findAll();
        repository.deleteById(1L);

        assertThat(snapshot).hasSize(5);
    }
}
