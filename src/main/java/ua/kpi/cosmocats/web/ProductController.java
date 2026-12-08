package ua.kpi.cosmocats.web;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
import java.net.URI;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import ua.kpi.cosmocats.domain.Product;
import ua.kpi.cosmocats.service.ProductService;
import ua.kpi.cosmocats.web.dto.ProductDto;
import ua.kpi.cosmocats.web.dto.ProductPageDto;
import ua.kpi.cosmocats.web.dto.ProductRequestDto;
import ua.kpi.cosmocats.web.mapper.ProductMapper;

/**
 * Implements the Product endpoints of src/main/resources/api-specs/cosmo-cats-api.yml.
 */
@RestController
@RequestMapping("/api/products")
public class ProductController {

    private static final int MIN_PAGE = 0;
    private static final int MIN_SIZE = 1;
    private static final int MAX_SIZE = 100;
    private static final String PAGE_MESSAGE = "must be greater than or equal to " + MIN_PAGE;
    private static final String SIZE_MESSAGE = "must be between " + MIN_SIZE + " and " + MAX_SIZE;
    private static final String ID_MESSAGE = "must be greater than 0";

    private final ProductService productService;
    private final ProductMapper productMapper;

    public ProductController(ProductService productService, ProductMapper productMapper) {
        this.productService = productService;
        this.productMapper = productMapper;
    }

    @GetMapping
    public ProductPageDto getProducts(
            @RequestParam(defaultValue = "0") @Min(value = MIN_PAGE, message = PAGE_MESSAGE) int page,
            @RequestParam(defaultValue = "10") @Min(value = MIN_SIZE, message = SIZE_MESSAGE)
            @Max(value = MAX_SIZE, message = SIZE_MESSAGE) int size) {
        return productMapper.toProductPageDto(productService.getProducts(page, size));
    }

    @GetMapping("/{id}")
    public ProductDto getProductById(@PathVariable @Positive(message = ID_MESSAGE) Long id) {
        return productMapper.toProductDto(productService.getProductById(id));
    }

    @PostMapping
    public ResponseEntity<ProductDto> createProduct(@RequestBody @Valid ProductRequestDto request) {
        Product created = productService.createProduct(productMapper.toProduct(request));
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(created.id())
                .toUri();
        return ResponseEntity.created(location).body(productMapper.toProductDto(created));
    }

    @PutMapping("/{id}")
    public ProductDto updateProduct(@PathVariable @Positive(message = ID_MESSAGE) Long id,
                                    @RequestBody @Valid ProductRequestDto request) {
        return productMapper.toProductDto(productService.updateProduct(id, productMapper.toProduct(request)));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteProduct(@PathVariable @Positive(message = ID_MESSAGE) Long id) {
        productService.deleteProduct(id);
        return ResponseEntity.noContent().build();
    }
}
