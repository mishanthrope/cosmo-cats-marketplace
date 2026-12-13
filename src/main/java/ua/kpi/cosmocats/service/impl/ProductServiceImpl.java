package ua.kpi.cosmocats.service.impl;

import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ua.kpi.cosmocats.domain.Product;
import ua.kpi.cosmocats.domain.repository.CategoryRepository;
import ua.kpi.cosmocats.domain.repository.ProductRepository;
import ua.kpi.cosmocats.service.PageResult;
import ua.kpi.cosmocats.service.ProductService;
import ua.kpi.cosmocats.service.exception.ProductNotFoundException;
import ua.kpi.cosmocats.service.exception.UnknownCategoryException;

/**
 * Reads run in read-only transactions (class default); every write method opens a read-write one.
 */
@Service
@Transactional(readOnly = true)
public class ProductServiceImpl implements ProductService {

    private final ProductRepository productRepository;
    private final CategoryRepository categoryRepository;

    public ProductServiceImpl(ProductRepository productRepository, CategoryRepository categoryRepository) {
        this.productRepository = productRepository;
        this.categoryRepository = categoryRepository;
    }

    @Override
    public PageResult<Product> getProducts(int page, int size) {
        List<Product> content = productRepository.findPage(page, size);
        return new PageResult<>(content, page, size, productRepository.count());
    }

    @Override
    public Product getProductById(Long id) {
        return productRepository.findById(id)
                .orElseThrow(() -> new ProductNotFoundException(id));
    }

    @Override
    @Transactional
    public Product createProduct(Product product) {
        requireExistingCategory(product.categoryId());
        return productRepository.save(product.withId(null));
    }

    @Override
    @Transactional
    public Product updateProduct(Long id, Product product) {
        requireExistingProduct(id);
        requireExistingCategory(product.categoryId());
        return productRepository.save(product.withId(id));
    }

    @Override
    @Transactional
    public void deleteProduct(Long id) {
        requireExistingProduct(id);
        productRepository.deleteById(id);
    }

    private void requireExistingProduct(Long id) {
        if (!productRepository.existsById(id)) {
            throw new ProductNotFoundException(id);
        }
    }

    private void requireExistingCategory(Long categoryId) {
        if (!categoryRepository.existsById(categoryId)) {
            throw new UnknownCategoryException(categoryId);
        }
    }
}
