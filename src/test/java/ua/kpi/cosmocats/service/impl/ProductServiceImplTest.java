package ua.kpi.cosmocats.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import ua.kpi.cosmocats.domain.Product;
import ua.kpi.cosmocats.domain.repository.CategoryRepository;
import ua.kpi.cosmocats.domain.repository.ProductRepository;
import ua.kpi.cosmocats.service.PageResult;
import ua.kpi.cosmocats.service.exception.ProductNotFoundException;
import ua.kpi.cosmocats.service.exception.UnknownCategoryException;

@ExtendWith(MockitoExtension.class)
class ProductServiceImplTest {

    @Mock
    private ProductRepository productRepository;

    @Mock
    private CategoryRepository categoryRepository;

    @InjectMocks
    private ProductServiceImpl productService;

    private static Product product(Long id, Long categoryId) {
        return new Product(id, "Nebula Catnip", "Space catnip", new BigDecimal("7.50"), 10, categoryId);
    }

    // ---- getProducts ----

    @Test
    void getProducts_returnsRequestedPageSortedById() {
        when(productRepository.findAll()).thenReturn(List.of(
                product(5L, 1L), product(2L, 1L), product(4L, 1L), product(1L, 1L), product(3L, 1L)));

        PageResult<Product> result = productService.getProducts(1, 2);

        assertThat(result.content()).extracting(Product::id).containsExactly(3L, 4L);
        assertThat(result.page()).isEqualTo(1);
        assertThat(result.size()).isEqualTo(2);
        assertThat(result.totalElements()).isEqualTo(5);
    }

    @Test
    void getProducts_returnsPartialLastPage() {
        when(productRepository.findAll()).thenReturn(List.of(product(1L, 1L), product(2L, 1L), product(3L, 1L)));

        PageResult<Product> result = productService.getProducts(1, 2);

        assertThat(result.content()).extracting(Product::id).containsExactly(3L);
        assertThat(result.totalElements()).isEqualTo(3);
    }

    @Test
    void getProducts_returnsEmptyContentWhenPageIsBeyondTheEnd() {
        when(productRepository.findAll()).thenReturn(List.of(product(1L, 1L), product(2L, 1L)));

        PageResult<Product> result = productService.getProducts(3, 10);

        assertThat(result.content()).isEmpty();
        assertThat(result.page()).isEqualTo(3);
        assertThat(result.size()).isEqualTo(10);
        assertThat(result.totalElements()).isEqualTo(2);
    }

    @Test
    void getProducts_returnsEmptyPageWhenRepositoryIsEmpty() {
        when(productRepository.findAll()).thenReturn(List.of());

        PageResult<Product> result = productService.getProducts(0, 10);

        assertThat(result.content()).isEmpty();
        assertThat(result.totalElements()).isZero();
    }

    // ---- getProductById ----

    @Test
    void getProductById_returnsProductWhenFound() {
        Product stored = product(7L, 1L);
        when(productRepository.findById(7L)).thenReturn(Optional.of(stored));

        assertThat(productService.getProductById(7L)).isEqualTo(stored);
    }

    @Test
    void getProductById_throwsProductNotFoundWhenMissing() {
        when(productRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> productService.getProductById(99L))
                .isInstanceOf(ProductNotFoundException.class)
                .hasMessage("Product with id 99 not found.");
    }

    // ---- createProduct ----

    @Test
    void createProduct_savesProductWithoutIdAndReturnsSavedOne() {
        Product saved = product(6L, 2L);
        when(categoryRepository.existsById(2L)).thenReturn(true);
        when(productRepository.save(any(Product.class))).thenReturn(saved);

        Product result = productService.createProduct(product(42L, 2L));

        ArgumentCaptor<Product> captor = ArgumentCaptor.forClass(Product.class);
        verify(productRepository).save(captor.capture());
        assertThat(captor.getValue().id()).as("client-supplied id must be ignored").isNull();
        assertThat(captor.getValue().name()).isEqualTo("Nebula Catnip");
        assertThat(captor.getValue().categoryId()).isEqualTo(2L);
        assertThat(result).isEqualTo(saved);
    }

    @Test
    void createProduct_throwsUnknownCategoryAndDoesNotSave() {
        when(categoryRepository.existsById(77L)).thenReturn(false);

        assertThatThrownBy(() -> productService.createProduct(product(null, 77L)))
                .isInstanceOf(UnknownCategoryException.class)
                .hasMessage("Category with id 77 does not exist.");
        verify(productRepository, never()).save(any());
    }

    // ---- updateProduct ----

    @Test
    void updateProduct_savesProductWithIdFromPath() {
        when(productRepository.existsById(3L)).thenReturn(true);
        when(categoryRepository.existsById(1L)).thenReturn(true);
        when(productRepository.save(any(Product.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Product result = productService.updateProduct(3L, product(null, 1L));

        assertThat(result.id()).isEqualTo(3L);
        assertThat(result.name()).isEqualTo("Nebula Catnip");
        verify(productRepository).save(product(3L, 1L));
    }

    @Test
    void updateProduct_checksProductExistenceBeforeCategory() {
        when(productRepository.existsById(3L)).thenReturn(true);
        when(categoryRepository.existsById(1L)).thenReturn(true);
        when(productRepository.save(any(Product.class))).thenAnswer(invocation -> invocation.getArgument(0));

        productService.updateProduct(3L, product(null, 1L));

        InOrder order = inOrder(productRepository, categoryRepository);
        order.verify(productRepository).existsById(3L);
        order.verify(categoryRepository).existsById(1L);
        order.verify(productRepository).save(any(Product.class));
    }

    @Test
    void updateProduct_throwsProductNotFoundWithoutCheckingCategory() {
        when(productRepository.existsById(99L)).thenReturn(false);

        assertThatThrownBy(() -> productService.updateProduct(99L, product(null, 77L)))
                .isInstanceOf(ProductNotFoundException.class)
                .hasMessage("Product with id 99 not found.");
        verifyNoInteractions(categoryRepository);
        verify(productRepository, never()).save(any());
    }

    @Test
    void updateProduct_throwsUnknownCategoryAndDoesNotSave() {
        when(productRepository.existsById(3L)).thenReturn(true);
        when(categoryRepository.existsById(77L)).thenReturn(false);

        assertThatThrownBy(() -> productService.updateProduct(3L, product(null, 77L)))
                .isInstanceOf(UnknownCategoryException.class)
                .hasMessage("Category with id 77 does not exist.");
        verify(productRepository, never()).save(any());
    }

    // ---- deleteProduct ----

    @Test
    void deleteProduct_deletesExistingProduct() {
        when(productRepository.existsById(4L)).thenReturn(true);

        productService.deleteProduct(4L);

        verify(productRepository).deleteById(4L);
    }

    @Test
    void deleteProduct_throwsProductNotFoundAndDoesNotDelete() {
        when(productRepository.existsById(99L)).thenReturn(false);

        assertThatThrownBy(() -> productService.deleteProduct(99L))
                .isInstanceOf(ProductNotFoundException.class)
                .hasMessage("Product with id 99 not found.");
        verify(productRepository, never()).deleteById(any());
    }
}
