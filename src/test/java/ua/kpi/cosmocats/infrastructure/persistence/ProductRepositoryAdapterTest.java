package ua.kpi.cosmocats.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import jakarta.persistence.PersistenceUnitUtil;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import ua.kpi.cosmocats.TestcontainersConfiguration;
import ua.kpi.cosmocats.domain.Product;
import ua.kpi.cosmocats.domain.exception.DuplicateProductNameException;
import ua.kpi.cosmocats.domain.repository.ProductRepository;
import ua.kpi.cosmocats.infrastructure.persistence.entity.CategoryEntity;
import ua.kpi.cosmocats.infrastructure.persistence.entity.ProductEntity;
import ua.kpi.cosmocats.infrastructure.persistence.jpa.ProductJpaRepository;

/**
 * Runs the adapter against a real PostgreSQL with the Liquibase schema and seed data.
 * Each test runs in a transaction that is rolled back afterwards.
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import({TestcontainersConfiguration.class, ProductRepositoryAdapter.class})
class ProductRepositoryAdapterTest {

    private static final long SEEDED_PRODUCTS = 5;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private ProductJpaRepository productJpaRepository;

    @Autowired
    private TestEntityManager entityManager;

    private PersistenceUnitUtil persistenceUnitUtil() {
        return entityManager.getEntityManager().getEntityManagerFactory().getPersistenceUnitUtil();
    }

    private static Product newProduct(String name, String price, Long categoryId) {
        return new Product(null, name, "Test product", new BigDecimal(price), 3, categoryId);
    }

    // ---- reads ----

    @Test
    void findById_returnsSeededProduct() {
        assertThat(productRepository.findById(2L)).contains(new Product(2L, "Nebula Catnip",
                "Catnip grown in the Orion Nebula greenhouses.", new BigDecimal("7.50"), 500, 2L));
    }

    @Test
    void findById_returnsEmptyForUnknownId() {
        assertThat(productRepository.findById(999L)).isEmpty();
    }

    @Test
    void findPage_returnsRequestedPageOrderedById() {
        assertThat(productRepository.findPage(0, 2)).extracting(Product::id).containsExactly(1L, 2L);
        assertThat(productRepository.findPage(1, 2)).extracting(Product::id).containsExactly(3L, 4L);
        assertThat(productRepository.findPage(2, 2)).extracting(Product::id).containsExactly(5L);
    }

    @Test
    void findPage_returnsEmptyListBeyondTheLastPage() {
        assertThat(productRepository.findPage(5, 10)).isEmpty();
    }

    @Test
    void count_countsAllProducts() {
        assertThat(productRepository.count()).isEqualTo(SEEDED_PRODUCTS);
    }

    @Test
    void existsById_reflectsStoredProducts() {
        assertThat(productRepository.existsById(1L)).isTrue();
        assertThat(productRepository.existsById(999L)).isFalse();
    }

    // ---- save ----

    @Test
    void save_insertsNewProductWithIdFromSequence() {
        Product saved = productRepository.save(newProduct("Comet Feather Wand", "12.5", 1L));

        assertThat(saved.id()).isGreaterThan(SEEDED_PRODUCTS);
        assertThat(saved.price()).isEqualTo(new BigDecimal("12.50"));
        assertThat(productRepository.findById(saved.id())).contains(saved);
        assertThat(productRepository.count()).isEqualTo(SEEDED_PRODUCTS + 1);
    }

    @Test
    void save_takesNewIdsFromTheProductSequence() {
        Long first = productRepository.save(newProduct("Comet Feather Wand", "12.50", 1L)).id();
        Long second = productRepository.save(newProduct("Meteor Mouse", "3.00", 1L)).id();

        assertThat(second).isEqualTo(first + 1);
        Long sequenceValue = jdbcTemplate.queryForObject("SELECT last_value FROM product_id_seq", Long.class);
        assertThat(sequenceValue).isEqualTo(second);
    }

    @Test
    void save_updatesExistingProduct() {
        Product changed = new Product(3L, "Laser Comet Pointer XL", null, new BigDecimal("39.99"), 7, 3L);

        productRepository.save(changed);

        assertThat(productRepository.findById(3L)).contains(changed);
        assertThat(productRepository.count()).isEqualTo(SEEDED_PRODUCTS);
    }

    @Test
    void save_allowsSameNameInAnotherCategory() {
        Product saved = productRepository.save(newProduct("Nebula Catnip", "5.00", 1L));

        assertThat(saved.id()).isNotNull();
    }

    @Test
    void save_rejectsDuplicateNameInSameCategoryOnInsert() {
        assertThatThrownBy(() -> productRepository.save(newProduct("Nebula Catnip", "5.00", 2L)))
                .isInstanceOf(DuplicateProductNameException.class)
                .hasMessage("A product with this name already exists in category 2.")
                .hasCauseInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void save_rejectsDuplicateNameInSameCategoryOnUpdate() {
        // Product 4 (Star-dust Tuna Snacks) is in category 2, like Nebula Catnip.
        Product renamed = new Product(4L, "Nebula Catnip", null, new BigDecimal("4.25"), 1000, 2L);

        assertThatThrownBy(() -> productRepository.save(renamed))
                .isInstanceOf(DuplicateProductNameException.class);
    }

    @Test
    void save_rejectsUnknownCategoryThroughForeignKey() {
        assertThatThrownBy(() -> productRepository.save(newProduct("Lost Toy", "1.00", 999L)))
                .isInstanceOf(DataIntegrityViolationException.class)
                .isNotInstanceOf(DuplicateProductNameException.class)
                .hasMessageContaining("fk_products_category");
    }

    // ---- category association ----

    @Test
    void toDomain_readsCategoryIdWithoutLoadingTheCategory() {
        entityManager.clear();
        ProductEntity entity = productJpaRepository.findById(2L).orElseThrow();

        assertThat(entity.toDomain().categoryId()).isEqualTo(2L);
        assertThat(persistenceUnitUtil().isLoaded(entity, "category")).as("category stays a lazy proxy").isFalse();
    }

    @Test
    void save_setsCategoryAsReferenceWithoutLoadingIt() {
        entityManager.clear();

        Product saved = productRepository.save(newProduct("Comet Feather Wand", "12.50", 3L));

        assertThat(saved.categoryId()).isEqualTo(3L);
        CategoryEntity category = entityManager.getEntityManager().getReference(CategoryEntity.class, 3L);
        assertThat(persistenceUnitUtil().isLoaded(category)).as("no SELECT on categories").isFalse();
        Long storedCategoryId = jdbcTemplate.queryForObject(
                "SELECT category_id FROM products WHERE id = ?", Long.class, saved.id());
        assertThat(storedCategoryId).isEqualTo(3L);
    }

    // ---- delete ----

    @Test
    void deleteById_removesProduct() {
        productRepository.deleteById(5L);

        assertThat(productRepository.existsById(5L)).isFalse();
        assertThat(productRepository.findPage(0, 10)).extracting(Product::id).containsExactly(1L, 2L, 3L, 4L);
    }

    // ---- schema ----

    @Test
    void schemaHasIndexesFromMigrations() {
        List<String> indexes = jdbcTemplate.queryForList(
                "SELECT indexname FROM pg_indexes WHERE tablename = 'products'", String.class);

        assertThat(indexes).contains(
                "pk_products", "idx_products_category_id", "uq_products_category_id_name", "idx_products_name");
    }
}
