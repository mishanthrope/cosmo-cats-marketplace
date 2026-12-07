package ua.kpi.cosmocats.service.impl;

import java.util.Comparator;
import java.util.List;
import org.springframework.stereotype.Service;
import ua.kpi.cosmocats.domain.Product;
import ua.kpi.cosmocats.domain.repository.CategoryRepository;
import ua.kpi.cosmocats.domain.repository.ProductRepository;
import ua.kpi.cosmocats.service.PageResult;
import ua.kpi.cosmocats.service.ProductService;
import ua.kpi.cosmocats.service.exception.ProductNotFoundException;
import ua.kpi.cosmocats.service.exception.UnknownCategoryException;

@Service
public class ProductServiceImpl implements ProductService {

    private final ProductRepository productRepository;
    private final CategoryRepository categoryRepository;

    public ProductServiceImpl(ProductRepository productRepository, CategoryRepository categoryRepository) {
        this.productRepository = productRepository;
        this.categoryRepository = categoryRepository;
    }

    @Override
    public PageResult<Product> getProducts(int page, int size) {
        List<Product> sorted = productRepository.findAll().stream()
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
        return productRepository.findById(id)
                .orElseThrow(() -> new ProductNotFoundException(id));
    }

    @Override
    public Product createProduct(Product product) {
        requireExistingCategory(product.categoryId());
        return productRepository.save(product.withId(null));
    }

    @Override
    public Product updateProduct(Long id, Product product) {
        requireExistingProduct(id);
        requireExistingCategory(product.categoryId());
        return productRepository.save(product.withId(id));
    }

    @Override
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
