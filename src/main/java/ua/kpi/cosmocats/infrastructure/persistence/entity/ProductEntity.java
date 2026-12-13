package ua.kpi.cosmocats.infrastructure.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.SequenceGenerator;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import ua.kpi.cosmocats.domain.Product;

/**
 * Row of the {@code products} table (see db/changelog/changes/003-create-products.yaml).
 */
@Entity
@Table(name = "products")
public class ProductEntity {

    /** Scale of the price column, NUMERIC(9, 2). */
    private static final int PRICE_SCALE = 2;

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "product_id_generator")
    // allocationSize must equal the increment of product_id_seq (002-create-product-id-sequence.yaml).
    @SequenceGenerator(name = "product_id_generator", sequenceName = "product_id_seq", allocationSize = 1)
    private Long id;

    @Column(name = "name", nullable = false, length = 100)
    private String name;

    @Column(name = "description", length = 1000)
    private String description;

    @Column(name = "price", nullable = false, precision = 9, scale = PRICE_SCALE)
    private BigDecimal price;

    @Column(name = "stock_quantity", nullable = false)
    private Integer stockQuantity;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "category_id", nullable = false)
    private CategoryEntity category;

    protected ProductEntity() {
        // for JPA
    }

    private ProductEntity(Product product, CategoryEntity category) {
        this.id = product.id();
        this.name = product.name();
        this.description = product.description();
        // The domain allows at most 2 decimals, so this never rounds; it makes "7.5" come back as "7.50" like reads do.
        this.price = product.price().setScale(PRICE_SCALE);
        this.stockQuantity = product.stockQuantity();
        this.category = category;
    }

    /**
     * @param category the product's category, typically a reference (proxy) that is never loaded
     */
    public static ProductEntity fromDomain(Product product, CategoryEntity category) {
        return new ProductEntity(product, category);
    }

    /** Reading the id of a lazy category proxy does not load the category. */
    public Product toDomain() {
        return new Product(id, name, description, price, stockQuantity, category.getId());
    }
}
