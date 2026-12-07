package ua.kpi.cosmocats.domain.repository;

import java.util.List;
import java.util.Optional;
import ua.kpi.cosmocats.domain.Product;

/**
 * Storage port for products. A product without an id gets one assigned on save.
 */
public interface ProductRepository {

    List<Product> findAll();

    Optional<Product> findById(Long id);

    Product save(Product product);

    boolean existsById(Long id);

    void deleteById(Long id);
}
