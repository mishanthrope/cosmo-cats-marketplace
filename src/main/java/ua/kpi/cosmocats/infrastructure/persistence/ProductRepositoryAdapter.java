package ua.kpi.cosmocats.infrastructure.persistence;

import java.util.List;
import java.util.Optional;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Repository;
import ua.kpi.cosmocats.domain.Product;
import ua.kpi.cosmocats.domain.exception.DuplicateProductNameException;
import ua.kpi.cosmocats.domain.repository.ProductRepository;
import ua.kpi.cosmocats.infrastructure.persistence.entity.ProductEntity;
import ua.kpi.cosmocats.infrastructure.persistence.jpa.CategoryJpaRepository;
import ua.kpi.cosmocats.infrastructure.persistence.jpa.ProductJpaRepository;

/**
 * Implements the domain {@link ProductRepository} port with Spring Data JPA.
 */
@Repository
public class ProductRepositoryAdapter implements ProductRepository {

    /** Created in db/changelog/changes/005-unique-product-name-per-category.yaml. */
    static final String UNIQUE_NAME_CONSTRAINT = "uq_products_category_id_name";

    private static final Sort BY_ID = Sort.by("id");

    private final ProductJpaRepository jpaRepository;
    private final CategoryJpaRepository categoryJpaRepository;

    public ProductRepositoryAdapter(ProductJpaRepository jpaRepository, CategoryJpaRepository categoryJpaRepository) {
        this.jpaRepository = jpaRepository;
        this.categoryJpaRepository = categoryJpaRepository;
    }

    @Override
    public List<Product> findPage(int page, int size) {
        return jpaRepository.findAllBy(PageRequest.of(page, size, BY_ID)).stream()
                .map(ProductEntity::toDomain)
                .toList();
    }

    @Override
    public long count() {
        return jpaRepository.count();
    }

    @Override
    public Optional<Product> findById(Long id) {
        return jpaRepository.findById(id).map(ProductEntity::toDomain);
    }

    /**
     * The category is set as a reference, so it is not loaded. Flushes right away, so a constraint
     * violation (unique name or foreign key) surfaces here, and can be translated, instead of at commit time.
     */
    @Override
    public Product save(Product product) {
        try {
            ProductEntity entity = ProductEntity.fromDomain(
                    product, categoryJpaRepository.getReferenceById(product.categoryId()));
            return jpaRepository.saveAndFlush(entity).toDomain();
        } catch (DataIntegrityViolationException ex) {
            if (violatesUniqueName(ex)) {
                throw new DuplicateProductNameException(product.categoryId(), ex);
            }
            throw ex;
        }
    }

    @Override
    public boolean existsById(Long id) {
        return jpaRepository.existsById(id);
    }

    @Override
    public void deleteById(Long id) {
        jpaRepository.deleteById(id);
    }

    private static boolean violatesUniqueName(DataIntegrityViolationException ex) {
        for (Throwable cause = ex; cause != null; cause = cause.getCause()) {
            if (cause instanceof ConstraintViolationException violation) {
                return UNIQUE_NAME_CONSTRAINT.equalsIgnoreCase(violation.getConstraintName());
            }
        }
        return false;
    }
}
