package ua.kpi.cosmocats.domain.repository;

import java.util.List;
import java.util.Optional;
import ua.kpi.cosmocats.domain.Product;
import ua.kpi.cosmocats.domain.exception.DuplicateProductNameException;

/**
 * Storage port for products. A product without an id gets one assigned on save.
 */
public interface ProductRepository {

    /** Products of the zero-based page {@code page}, ordered by id. */
    List<Product> findPage(int page, int size);

    long count();

    Optional<Product> findById(Long id);

    /**
     * Inserts a product without an id, or replaces the stored product with the same id.
     *
     * @throws DuplicateProductNameException if its category already has a product with this name
     */
    Product save(Product product);

    boolean existsById(Long id);

    void deleteById(Long id);
}
