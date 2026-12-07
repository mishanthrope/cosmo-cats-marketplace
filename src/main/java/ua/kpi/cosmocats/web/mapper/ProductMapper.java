package ua.kpi.cosmocats.web.mapper;

import org.springframework.stereotype.Component;
import ua.kpi.cosmocats.domain.Product;
import ua.kpi.cosmocats.service.PageResult;
import ua.kpi.cosmocats.web.dto.ProductDto;
import ua.kpi.cosmocats.web.dto.ProductPageDto;
import ua.kpi.cosmocats.web.dto.ProductRequestDto;

@Component
public class ProductMapper {

    public ProductDto toProductDto(Product product) {
        return new ProductDto(
                product.id(),
                product.name(),
                product.description(),
                product.price(),
                product.stockQuantity(),
                product.categoryId());
    }

    /**
     * Builds a product without an id: the service assigns it on create, and takes it from the path on update.
     */
    public Product toProduct(ProductRequestDto dto) {
        return new Product(
                null,
                dto.name().strip(),
                dto.description(),
                dto.price(),
                dto.stockQuantity(),
                dto.categoryId());
    }

    public ProductPageDto toProductPageDto(PageResult<Product> page) {
        return new ProductPageDto(
                page.content().stream().map(this::toProductDto).toList(),
                page.page(),
                page.size(),
                page.totalElements());
    }
}
