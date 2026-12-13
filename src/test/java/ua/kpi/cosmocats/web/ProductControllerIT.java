package ua.kpi.cosmocats.web;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.ResultMatcher;
import ua.kpi.cosmocats.config.SecurityConfiguration;
import ua.kpi.cosmocats.domain.Product;
import ua.kpi.cosmocats.domain.exception.DuplicateProductNameException;
import ua.kpi.cosmocats.domain.exception.InvalidDomainObjectException;
import ua.kpi.cosmocats.service.PageResult;
import ua.kpi.cosmocats.service.ProductService;
import ua.kpi.cosmocats.service.exception.ProductNotFoundException;
import ua.kpi.cosmocats.service.exception.UnknownCategoryException;
import ua.kpi.cosmocats.web.mapper.ProductMapper;

/**
 * Thin integration test of the web layer: real MVC config, validation, mapper and exception handler;
 * the service is mocked. Named *IT so the course's integrationTest task picks it up.
 * Runs with the real security chain and a mock user (@WithMockUser): these tests are about the API
 * contract, not about authentication, which ProductSecurityIT covers.
 */
@WebMvcTest(ProductController.class)
@Import({ProductMapper.class, SecurityConfiguration.class})
@WithMockUser
class ProductControllerIT {

    private static final String PRODUCTS = "/api/products";
    private static final String ERRORS = "https://cosmo-cats.market/errors/";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private ProductService productService;

    // ---------- helpers ----------

    private static Map<String, Object> validBody() {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("name", "Nebula Catnip");
        body.put("description", "Catnip grown in the Orion Nebula greenhouses.");
        body.put("price", new BigDecimal("7.50"));
        body.put("stockQuantity", 500);
        body.put("categoryId", 2);
        return body;
    }

    private static Map<String, Object> bodyWith(String field, Object value) {
        Map<String, Object> body = validBody();
        body.put(field, value);
        return body;
    }

    private static Map<String, Object> bodyWithout(String field) {
        Map<String, Object> body = validBody();
        body.remove(field);
        return body;
    }

    private static Product storedProduct(long id) {
        return new Product(id, "Nebula Catnip", "Catnip grown in the Orion Nebula greenhouses.",
                new BigDecimal("7.50"), 500, 2L);
    }

    private ResultActions postJson(Object body) throws Exception {
        return mockMvc.perform(post(PRODUCTS)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(body)));
    }

    private ResultActions putJson(String path, Object body) throws Exception {
        return mockMvc.perform(put(path)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(body)));
    }

    /** Checks the RFC 9457 fields common to every problem response. */
    private static ResultMatcher problem(int status, String type, String title, String instance) {
        List<ResultMatcher> matchers = List.of(
                status().is(status),
                content().contentType(MediaType.APPLICATION_PROBLEM_JSON),
                jsonPath("$.type").value(ERRORS + type),
                jsonPath("$.title").value(title),
                jsonPath("$.status").value(status),
                jsonPath("$.instance").value(instance));
        return result -> {
            for (ResultMatcher matcher : matchers) {
                matcher.match(result);
            }
        };
    }

    private static ResultMatcher validationProblem(String instance) {
        return problem(400, "validation", "Validation failed", instance);
    }

    // ---------- GET /api/products ----------

    @Test
    void getProducts_returnsPageWithDefaultPagination() throws Exception {
        when(productService.getProducts(0, 10))
                .thenReturn(new PageResult<>(List.of(storedProduct(1L), storedProduct(2L)), 0, 10, 2));

        mockMvc.perform(get(PRODUCTS))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.content", hasSize(2)))
                .andExpect(jsonPath("$.content[0].id").value(1))
                .andExpect(jsonPath("$.content[0].name").value("Nebula Catnip"))
                .andExpect(jsonPath("$.content[0].price").value(7.50))
                .andExpect(jsonPath("$.content[0].stockQuantity").value(500))
                .andExpect(jsonPath("$.content[0].categoryId").value(2))
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(10))
                .andExpect(jsonPath("$.totalElements").value(2));
    }

    @Test
    void getProducts_passesPageAndSizeToService() throws Exception {
        when(productService.getProducts(2, 100)).thenReturn(new PageResult<>(List.of(), 2, 100, 5));

        mockMvc.perform(get(PRODUCTS).param("page", "2").param("size", "100"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(0)))
                .andExpect(jsonPath("$.page").value(2))
                .andExpect(jsonPath("$.size").value(100))
                .andExpect(jsonPath("$.totalElements").value(5));
    }

    @Test
    void getProducts_acceptsLowestPageAndSize() throws Exception {
        when(productService.getProducts(0, 1)).thenReturn(new PageResult<>(List.of(storedProduct(1L)), 0, 1, 5));

        mockMvc.perform(get(PRODUCTS).param("page", "0").param("size", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.size").value(1));
        verify(productService).getProducts(0, 1);
    }

    @Test
    void getProducts_rejectsNegativePage() throws Exception {
        mockMvc.perform(get(PRODUCTS).param("page", "-1"))
                .andExpect(validationProblem(PRODUCTS))
                .andExpect(jsonPath("$.detail").value("Parameter 'page' must be greater than or equal to 0."))
                .andExpect(jsonPath("$.errors", hasSize(1)))
                .andExpect(jsonPath("$.errors[0].field").value("page"))
                .andExpect(jsonPath("$.errors[0].message").value("must be greater than or equal to 0"));
        verifyNoInteractions(productService);
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "101"})
    void getProducts_rejectsSizeOutOfBounds(String size) throws Exception {
        mockMvc.perform(get(PRODUCTS).param("size", size))
                .andExpect(validationProblem(PRODUCTS))
                .andExpect(jsonPath("$.detail").value("Parameter 'size' must be between 1 and 100."))
                .andExpect(jsonPath("$.errors", hasSize(1)))
                .andExpect(jsonPath("$.errors[0].field").value("size"))
                .andExpect(jsonPath("$.errors[0].message").value("must be between 1 and 100"));
        verifyNoInteractions(productService);
    }

    @Test
    void getProducts_reportsAllInvalidParametersSortedByName() throws Exception {
        mockMvc.perform(get(PRODUCTS).param("page", "-1").param("size", "500"))
                .andExpect(validationProblem(PRODUCTS))
                .andExpect(jsonPath("$.detail").value("Parameter 'page' must be greater than or equal to 0. "
                        + "Parameter 'size' must be between 1 and 100."))
                .andExpect(jsonPath("$.errors[*].field", contains("page", "size")));
    }

    @Test
    void getProducts_rejectsNonNumericPageWithoutEchoingInput() throws Exception {
        mockMvc.perform(get(PRODUCTS).param("page", "abc<script>"))
                .andExpect(validationProblem(PRODUCTS))
                .andExpect(jsonPath("$.detail").value("Parameter 'page' must be a valid integer."))
                .andExpect(jsonPath("$.errors", hasSize(1)))
                .andExpect(jsonPath("$.errors[0].field").value("page"))
                .andExpect(jsonPath("$.errors[0].message").value("must be a valid integer"))
                .andExpect(content().string(not(containsString("abc"))));
        verifyNoInteractions(productService);
    }

    // ---------- GET /api/products/{id} ----------

    @Test
    void getProductById_returnsProduct() throws Exception {
        when(productService.getProductById(1L)).thenReturn(storedProduct(1L));

        mockMvc.perform(get(PRODUCTS + "/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.name").value("Nebula Catnip"))
                .andExpect(jsonPath("$.description").value("Catnip grown in the Orion Nebula greenhouses."))
                .andExpect(jsonPath("$.price").value(7.50))
                .andExpect(jsonPath("$.stockQuantity").value(500))
                .andExpect(jsonPath("$.categoryId").value(2));
    }

    @Test
    void getProductById_returns404WhenProductIsUnknown() throws Exception {
        when(productService.getProductById(99L)).thenThrow(new ProductNotFoundException(99L));

        mockMvc.perform(get(PRODUCTS + "/99"))
                .andExpect(problem(404, "not-found", "Resource not found", PRODUCTS + "/99"))
                .andExpect(jsonPath("$.detail").value("Product with id 99 not found."))
                .andExpect(jsonPath("$.errors").doesNotExist());
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "-5"})
    void getProductById_rejectsNonPositiveId(String id) throws Exception {
        mockMvc.perform(get(PRODUCTS + "/" + id))
                .andExpect(validationProblem(PRODUCTS + "/" + id))
                .andExpect(jsonPath("$.detail").value("Parameter 'id' must be greater than 0."))
                .andExpect(jsonPath("$.errors[0].field").value("id"))
                .andExpect(jsonPath("$.errors[0].message").value("must be greater than 0"));
        verifyNoInteractions(productService);
    }

    @Test
    void getProductById_rejectsNonNumericIdWithoutEchoingInput() throws Exception {
        mockMvc.perform(get(PRODUCTS + "/xyz"))
                .andExpect(validationProblem(PRODUCTS + "/xyz"))
                .andExpect(jsonPath("$.detail").value("Parameter 'id' must be a valid integer."))
                .andExpect(jsonPath("$.errors[0].field").value("id"));
        verifyNoInteractions(productService);
    }

    // ---------- POST /api/products ----------

    @Test
    void createProduct_returns201WithLocationAndBody() throws Exception {
        when(productService.createProduct(any(Product.class))).thenReturn(storedProduct(6L));

        postJson(validBody())
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", endsWith(PRODUCTS + "/6")))
                .andExpect(jsonPath("$.id").value(6))
                .andExpect(jsonPath("$.name").value("Nebula Catnip"))
                .andExpect(jsonPath("$.categoryId").value(2));
        verify(productService).createProduct(new Product(null, "Nebula Catnip",
                "Catnip grown in the Orion Nebula greenhouses.", new BigDecimal("7.50"), 500, 2L));
    }

    @Test
    void createProduct_trimsNameBeforeSaving() throws Exception {
        when(productService.createProduct(any(Product.class))).thenReturn(storedProduct(6L));

        postJson(bodyWith("name", "  Nebula Catnip  "))
                .andExpect(status().isCreated());
        verify(productService).createProduct(new Product(null, "Nebula Catnip",
                "Catnip grown in the Orion Nebula greenhouses.", new BigDecimal("7.50"), 500, 2L));
    }

    @Test
    void createProduct_acceptsBoundaryValues() throws Exception {
        when(productService.createProduct(any(Product.class))).thenReturn(storedProduct(6L));
        Map<String, Object> body = validBody();
        body.put("name", "ab");
        body.put("price", new BigDecimal("0.01"));
        body.put("stockQuantity", 0);

        postJson(body).andExpect(status().isCreated());
    }

    @Test
    void createProduct_rejectsBlankName() throws Exception {
        postJson(bodyWith("name", "   "))
                .andExpect(validationProblem(PRODUCTS))
                .andExpect(jsonPath("$.errors[*].field", contains("name", "name")))
                .andExpect(jsonPath("$.errors[*].message", containsInAnyOrder(
                        "must not be blank", "must be between 2 and 100 characters long")));
        verifyNoInteractions(productService);
    }

    @Test
    void createProduct_rejectsNameTooShortAfterTrimming() throws Exception {
        postJson(bodyWith("name", " a "))
                .andExpect(validationProblem(PRODUCTS))
                .andExpect(jsonPath("$.detail").value("Field 'name' must be between 2 and 100 characters long."))
                .andExpect(jsonPath("$.errors", hasSize(1)))
                .andExpect(jsonPath("$.errors[0].field").value("name"))
                .andExpect(jsonPath("$.errors[0].message").value("must be between 2 and 100 characters long"));
        verifyNoInteractions(productService);
    }

    @Test
    void createProduct_rejectsNameTooLong() throws Exception {
        postJson(bodyWith("name", "x".repeat(101)))
                .andExpect(validationProblem(PRODUCTS))
                .andExpect(jsonPath("$.errors[0].field").value("name"))
                .andExpect(jsonPath("$.errors[0].message").value("must be between 2 and 100 characters long"));
        verifyNoInteractions(productService);
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "-1.50"})
    void createProduct_rejectsNonPositivePrice(String price) throws Exception {
        postJson(bodyWith("price", new BigDecimal(price)))
                .andExpect(validationProblem(PRODUCTS))
                .andExpect(jsonPath("$.detail").value("Field 'price' must be greater than 0."))
                .andExpect(jsonPath("$.errors[0].field").value("price"))
                .andExpect(jsonPath("$.errors[0].message").value("must be greater than 0"));
        verifyNoInteractions(productService);
    }

    @Test
    void createProduct_rejectsPriceWithMoreThanTwoDecimals() throws Exception {
        postJson(bodyWith("price", new BigDecimal("7.505")))
                .andExpect(validationProblem(PRODUCTS))
                .andExpect(jsonPath("$.detail").value("Field 'price' must have at most 2 decimal places."))
                .andExpect(jsonPath("$.errors[0].field").value("price"))
                .andExpect(jsonPath("$.errors[0].message").value("must have at most 2 decimal places"));
        verifyNoInteractions(productService);
    }

    @Test
    void createProduct_rejectsNegativeStock() throws Exception {
        postJson(bodyWith("stockQuantity", -1))
                .andExpect(validationProblem(PRODUCTS))
                .andExpect(jsonPath("$.detail").value("Field 'stockQuantity' must be greater than or equal to 0."))
                .andExpect(jsonPath("$.errors[0].field").value("stockQuantity"))
                .andExpect(jsonPath("$.errors[0].message").value("must be greater than or equal to 0"));
        verifyNoInteractions(productService);
    }

    @Test
    void createProduct_rejectsMissingCategoryId() throws Exception {
        postJson(bodyWithout("categoryId"))
                .andExpect(validationProblem(PRODUCTS))
                .andExpect(jsonPath("$.detail").value("Field 'categoryId' must not be null."))
                .andExpect(jsonPath("$.errors", hasSize(1)))
                .andExpect(jsonPath("$.errors[0].field").value("categoryId"))
                .andExpect(jsonPath("$.errors[0].message").value("must not be null"));
        verifyNoInteractions(productService);
    }

    @Test
    void createProduct_reportsEveryInvalidFieldSortedByName() throws Exception {
        Map<String, Object> body = validBody();
        body.put("stockQuantity", -1);
        body.put("price", BigDecimal.ZERO);
        body.remove("categoryId");

        postJson(body)
                .andExpect(validationProblem(PRODUCTS))
                .andExpect(jsonPath("$.errors[*].field", contains("categoryId", "price", "stockQuantity")));
    }

    @Test
    void createProduct_returns400WhenCategoryIsUnknown() throws Exception {
        when(productService.createProduct(any(Product.class))).thenThrow(new UnknownCategoryException(2L));

        postJson(validBody())
                .andExpect(validationProblem(PRODUCTS))
                .andExpect(jsonPath("$.detail").value("Category with id 2 does not exist."));
    }

    @Test
    void createProduct_returns400WhenDomainInvariantIsBroken() throws Exception {
        when(productService.createProduct(any(Product.class)))
                .thenThrow(new InvalidDomainObjectException("Product price must be greater than 0."));

        postJson(validBody())
                .andExpect(validationProblem(PRODUCTS))
                .andExpect(jsonPath("$.detail").value("Product price must be greater than 0."));
    }

    @Test
    void createProduct_returns409WhenNameIsTakenInCategory() throws Exception {
        when(productService.createProduct(any(Product.class))).thenThrow(new DuplicateProductNameException(2L, null));

        postJson(validBody())
                .andExpect(problem(409, "conflict", "Resource conflict", PRODUCTS))
                .andExpect(jsonPath("$.detail").value("A product with this name already exists in category 2."))
                .andExpect(jsonPath("$.errors").doesNotExist());
    }

    @Test
    void createProduct_returns400ForMalformedJson() throws Exception {
        mockMvc.perform(post(PRODUCTS).contentType(MediaType.APPLICATION_JSON).content("{\"name\": "))
                .andExpect(problem(400, "malformed-request", "Malformed request", PRODUCTS))
                .andExpect(jsonPath("$.detail").value("Request body is missing or is not valid JSON."));
        verifyNoInteractions(productService);
    }

    @Test
    void createProduct_returns415ForWrongContentType() throws Exception {
        mockMvc.perform(post(PRODUCTS).contentType(MediaType.TEXT_PLAIN).content("Nebula Catnip"))
                .andExpect(problem(415, "unsupported-media-type", "Unsupported media type", PRODUCTS))
                .andExpect(jsonPath("$.detail").value("Request body must be sent as application/json."));
        verifyNoInteractions(productService);
    }

    @Test
    void createProduct_returns500WithGenericMessageOnUnexpectedError() throws Exception {
        when(productService.createProduct(any(Product.class)))
                .thenThrow(new IllegalStateException("database password is hunter2"));

        postJson(validBody())
                .andExpect(problem(500, "internal", "Internal server error", PRODUCTS))
                .andExpect(jsonPath("$.detail").value("An unexpected error occurred. Please try again later."))
                .andExpect(content().string(not(containsString("hunter2"))));
    }

    // ---------- PUT /api/products/{id} ----------

    @Test
    void updateProduct_returns200WithUpdatedProduct() throws Exception {
        when(productService.updateProduct(eq(3L), any(Product.class))).thenReturn(storedProduct(3L));

        putJson(PRODUCTS + "/3", validBody())
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.id").value(3))
                .andExpect(jsonPath("$.name").value("Nebula Catnip"));
        verify(productService).updateProduct(3L, new Product(null, "Nebula Catnip",
                "Catnip grown in the Orion Nebula greenhouses.", new BigDecimal("7.50"), 500, 2L));
    }

    @Test
    void updateProduct_rejectsInvalidBody() throws Exception {
        Map<String, Object> body = bodyWith("name", " a ");
        body.put("price", new BigDecimal("1.999"));

        putJson(PRODUCTS + "/3", body)
                .andExpect(validationProblem(PRODUCTS + "/3"))
                .andExpect(jsonPath("$.detail").value("Field 'name' must be between 2 and 100 characters long. "
                        + "Field 'price' must have at most 2 decimal places."))
                .andExpect(jsonPath("$.errors[*].field", contains("name", "price")));
        verifyNoInteractions(productService);
    }

    @Test
    void updateProduct_rejectsNonPositiveId() throws Exception {
        putJson(PRODUCTS + "/0", validBody())
                .andExpect(validationProblem(PRODUCTS + "/0"))
                .andExpect(jsonPath("$.detail").value("Parameter 'id' must be greater than 0."))
                .andExpect(jsonPath("$.errors[0].field").value("id"));
        verifyNoInteractions(productService);
    }

    @Test
    void updateProduct_returns404WhenProductIsUnknown() throws Exception {
        when(productService.updateProduct(eq(99L), any(Product.class))).thenThrow(new ProductNotFoundException(99L));

        putJson(PRODUCTS + "/99", validBody())
                .andExpect(problem(404, "not-found", "Resource not found", PRODUCTS + "/99"))
                .andExpect(jsonPath("$.detail").value("Product with id 99 not found."));
    }

    @Test
    void updateProduct_returns400WhenCategoryIsUnknown() throws Exception {
        when(productService.updateProduct(eq(3L), any(Product.class))).thenThrow(new UnknownCategoryException(2L));

        putJson(PRODUCTS + "/3", validBody())
                .andExpect(validationProblem(PRODUCTS + "/3"))
                .andExpect(jsonPath("$.detail").value("Category with id 2 does not exist."));
    }

    @Test
    void updateProduct_returns409WhenNameIsTakenInCategory() throws Exception {
        when(productService.updateProduct(eq(3L), any(Product.class)))
                .thenThrow(new DuplicateProductNameException(2L, null));

        putJson(PRODUCTS + "/3", validBody())
                .andExpect(problem(409, "conflict", "Resource conflict", PRODUCTS + "/3"))
                .andExpect(jsonPath("$.detail").value("A product with this name already exists in category 2."));
    }

    // ---------- DELETE /api/products/{id} ----------

    @Test
    void deleteProduct_returns204() throws Exception {
        mockMvc.perform(delete(PRODUCTS + "/4"))
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));
        verify(productService).deleteProduct(4L);
    }

    @Test
    void deleteProduct_returns404WhenProductIsUnknown() throws Exception {
        doThrow(new ProductNotFoundException(99L)).when(productService).deleteProduct(99L);

        mockMvc.perform(delete(PRODUCTS + "/99"))
                .andExpect(problem(404, "not-found", "Resource not found", PRODUCTS + "/99"))
                .andExpect(jsonPath("$.detail").value("Product with id 99 not found."));
    }

    @Test
    void deleteProduct_rejectsNonPositiveId() throws Exception {
        mockMvc.perform(delete(PRODUCTS + "/-1"))
                .andExpect(validationProblem(PRODUCTS + "/-1"))
                .andExpect(jsonPath("$.errors[0].field").value("id"));
        verifyNoInteractions(productService);
    }

    // ---------- framework errors ----------

    @Test
    void unsupportedMethod_returns405() throws Exception {
        mockMvc.perform(patch(PRODUCTS + "/1"))
                .andExpect(problem(405, "method-not-allowed", "Method not allowed", PRODUCTS + "/1"))
                .andExpect(jsonPath("$.detail").value("This HTTP method is not supported for the requested resource."));
        verifyNoInteractions(productService);
    }

    @Test
    void unknownPath_returns404() throws Exception {
        mockMvc.perform(get("/api/unknown"))
                .andExpect(problem(404, "not-found", "Resource not found", "/api/unknown"))
                .andExpect(jsonPath("$.detail").value("No resource exists at this path."));
    }
}
