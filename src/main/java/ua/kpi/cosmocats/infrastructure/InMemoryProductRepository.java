package ua.kpi.cosmocats.infrastructure;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import org.springframework.stereotype.Repository;
import ua.kpi.cosmocats.domain.Product;
import ua.kpi.cosmocats.domain.repository.ProductRepository;

/**
 * In-memory product storage with mock data. Replaced by a database in later labs.
 */
@Repository
public class InMemoryProductRepository implements ProductRepository {

    private final Map<Long, Product> products = new ConcurrentHashMap<>();
    private final AtomicLong idSequence = new AtomicLong();

    public InMemoryProductRepository() {
        mockProducts().forEach(this::insert);
    }

    @Override
    public List<Product> findAll() {
        return List.copyOf(products.values());
    }

    @Override
    public Optional<Product> findById(Long id) {
        return Optional.ofNullable(products.get(id));
    }

    @Override
    public Product save(Product product) {
        return product.id() == null ? insert(product) : put(product);
    }

    @Override
    public boolean existsById(Long id) {
        return products.containsKey(id);
    }

    @Override
    public void deleteById(Long id) {
        products.remove(id);
    }

    private Product insert(Product product) {
        return put(product.withId(idSequence.incrementAndGet()));
    }

    private Product put(Product product) {
        products.put(product.id(), product);
        return product;
    }

    private static List<Product> mockProducts() {
        return List.of(
                new Product(null, "Anti-gravity Yarn Ball",
                        "A yarn ball that floats in zero-g and never rolls under the sofa.",
                        new BigDecimal("19.99"), 120, 1L),
                new Product(null, "Nebula Catnip",
                        "Catnip grown in the Orion Nebula greenhouses.",
                        new BigDecimal("7.50"), 500, 2L),
                new Product(null, "Laser Comet Pointer",
                        "A pointer that draws comet trails across the ship's hull.",
                        new BigDecimal("34.00"), 45, 1L),
                new Product(null, "Star-dust Tuna Snacks",
                        "Freeze-dried tuna sprinkled with edible star dust.",
                        new BigDecimal("4.25"), 1000, 2L),
                new Product(null, "Orbital Scratching Post",
                        "A scratching post that orbits its owner in low gravity.",
                        new BigDecimal("89.90"), 12, 3L));
    }
}
