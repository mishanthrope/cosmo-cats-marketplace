package ua.kpi.cosmocats.web.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;
import ua.kpi.cosmocats.domain.Product;
import ua.kpi.cosmocats.service.PageResult;
import ua.kpi.cosmocats.web.dto.ProductDto;
import ua.kpi.cosmocats.web.dto.ProductPageDto;
import ua.kpi.cosmocats.web.dto.ProductRequestDto;

class ProductMapperTest {

    private final ProductMapper mapper = new ProductMapper();

    private static Product product(long id) {
        return new Product(id, "Nebula Catnip", "Space catnip", new BigDecimal("7.50"), 500, 2L);
    }

    @Test
    void toProductDto_copiesAllFields() {
        ProductDto dto = mapper.toProductDto(product(1L));

        assertThat(dto).isEqualTo(
                new ProductDto(1L, "Nebula Catnip", "Space catnip", new BigDecimal("7.50"), 500, 2L));
    }

    @Test
    void toProduct_copiesAllFieldsWithoutId() {
        ProductRequestDto request =
                new ProductRequestDto("Laser Pointer", "Comet trails", new BigDecimal("34.00"), 45, 1L);

        Product product = mapper.toProduct(request);

        assertThat(product.id()).isNull();
        assertThat(product.name()).isEqualTo("Laser Pointer");
        assertThat(product.description()).isEqualTo("Comet trails");
        assertThat(product.price()).isEqualByComparingTo("34.00");
        assertThat(product.stockQuantity()).isEqualTo(45);
        assertThat(product.categoryId()).isEqualTo(1L);
    }

    @Test
    void toProductPageDto_mapsContentAndPagingFields() {
        PageResult<Product> page = new PageResult<>(List.of(product(1L), product(2L)), 3, 2, 8);

        ProductPageDto dto = mapper.toProductPageDto(page);

        assertThat(dto.content()).extracting(ProductDto::id).containsExactly(1L, 2L);
        assertThat(dto.page()).isEqualTo(3);
        assertThat(dto.size()).isEqualTo(2);
        assertThat(dto.totalElements()).isEqualTo(8);
    }

    @Test
    void requestDto_stripsNameAndKeepsNull() {
        assertThat(new ProductRequestDto("  Catnip \t", null, BigDecimal.ONE, 1, 1L).name()).isEqualTo("Catnip");
        assertThat(new ProductRequestDto(null, null, BigDecimal.ONE, 1, 1L).name()).isNull();
    }
}
