package ua.kpi.cosmocats.service;

import ua.kpi.cosmocats.domain.Product;

public interface ProductService {

    PageResult<Product> getProducts(int page, int size);

    Product getProductById(Long id);

    Product createProduct(Product product);

    Product updateProduct(Long id, Product product);

    void deleteProduct(Long id);
}
