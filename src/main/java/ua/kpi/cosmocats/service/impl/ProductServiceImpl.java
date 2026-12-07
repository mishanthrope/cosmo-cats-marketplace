package ua.kpi.cosmocats.service.impl;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import org.springframework.stereotype.Service;
import ua.kpi.cosmocats.domain.Product;
import ua.kpi.cosmocats.service.PageResult;
import ua.kpi.cosmocats.service.ProductService;
import ua.kpi.cosmocats.service.exception.ProductNotFoundException;

/**
 * In-memory product storage with mock data. Replaced by a database in later labs.
 */
@Service
public class ProductServiceImpl implements ProductService {

    private final Map<Long, Product> products = new ConcurrentHashMap<>();
    private final AtomicLong idSequence = new AtomicLong();

    public ProductServiceImpl() {
        mockProducts().forEach(this::createProduct);
    }

    @Override
    public PageResult<Product> getProducts(int page, int size) {
        List<Product> sorted = products.values().stream()
                .sorted(Comparator.comparing(Product::id))
                .toList();
        List<Product> content = sorted.stream()
                .skip((long) page * size)
                .limit(size)
                .toList();
        return new PageResult<>(content, page, size, sorted.size());
    }

    @Override
    public Product getProductById(Long id) {
        Product product = products.get(id);
        if (product == null) {
            throw new ProductNotFoundException(id);
        }
        return product;
    }

    @Override
    public Product createProduct(Product product) {
        Product saved = product.withId(idSequence.incrementAndGet());
        products.put(saved.id(), saved);
        return saved;
    }

    @Override
    public Product updateProduct(Long id, Product product) {
        Product updated = product.withId(id);
        if (products.replace(id, updated) == null) {
            throw new ProductNotFoundException(id);
        }
        return updated;
    }

    @Override
    public void deleteProduct(Long id) {
        products.remove(id);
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
