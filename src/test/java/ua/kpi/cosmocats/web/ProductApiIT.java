package ua.kpi.cosmocats.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import ua.kpi.cosmocats.TestcontainersConfiguration;
import ua.kpi.cosmocats.web.security.ApiKeyAuthenticationFilter;

/**
 * Full integration test: HTTP request -> security filter chain -> controller -> service (real
 * transactions) -> JPA -> PostgreSQL. Requests authenticate with the configured API key (through the
 * real filter); one test uses a mock JWT instead, one sends no credentials at all.
 * Not @Transactional, so every request commits like in production; products added by a test are
 * removed before the next one, and seeded products are only read.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class ProductApiIT {

    private static final String PRODUCTS = "/api/products";
    private static final String ERRORS = "https://cosmo-cats.market/errors/";
    private static final long LAST_SEEDED_ID = 5;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Value("${cosmo-cats.security.api-key}")
    private String apiKey;

    @BeforeEach
    void removeProductsCreatedByTests() {
        jdbcTemplate.update("DELETE FROM products WHERE id > ?", LAST_SEEDED_ID);
    }

    private static Map<String, Object> body(String name, String price, long categoryId) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("name", name);
        body.put("description", "Made in the integration test.");
        body.put("price", new BigDecimal(price));
        body.put("stockQuantity", 8);
        body.put("categoryId", categoryId);
        return body;
    }

    /** Every request goes through the real security chain, authenticated with the configured API key. */
    private ResultActions perform(MockHttpServletRequestBuilder request) throws Exception {
        return mockMvc.perform(request.header(ApiKeyAuthenticationFilter.HEADER, apiKey));
    }

    private ResultActions postJson(Object body) throws Exception {
        return perform(post(PRODUCTS)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(body)));
    }

    private ResultActions putJson(String path, Object body) throws Exception {
        return perform(put(path)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(body)));
    }

    private long createProduct(String name, long categoryId) throws Exception {
        String json = postJson(body(name, "9.99", categoryId))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        JsonNode node = objectMapper.readTree(json);
        return node.get("id").asLong();
    }

    // ---- reads of the seeded data ----

    @Test
    void getProducts_returnsSeededProductsPagedByTheDatabase() throws Exception {
        perform(get(PRODUCTS).param("page", "1").param("size", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].id", contains(3, 4)))
                .andExpect(jsonPath("$.content[*].name", contains("Laser Comet Pointer", "Star-dust Tuna Snacks")))
                .andExpect(jsonPath("$.page").value(1))
                .andExpect(jsonPath("$.size").value(2))
                .andExpect(jsonPath("$.totalElements").value(5));
    }

    @Test
    void getProductById_returnsSeededProduct() throws Exception {
        perform(get(PRODUCTS + "/2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(2))
                .andExpect(jsonPath("$.name").value("Nebula Catnip"))
                .andExpect(jsonPath("$.price").value(7.50))
                .andExpect(jsonPath("$.stockQuantity").value(500))
                .andExpect(jsonPath("$.categoryId").value(2));
    }

    @Test
    void getProductById_returns404ForUnknownId() throws Exception {
        perform(get(PRODUCTS + "/999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.type").value(ERRORS + "not-found"));
    }

    // ---- create ----

    @Test
    void createProduct_storesProductThatCanBeReadBack() throws Exception {
        MockHttpServletResponse response = postJson(body("  Comet Feather Wand ", "12.5", 1))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Comet Feather Wand"))
                .andExpect(jsonPath("$.price").value(12.50))
                .andReturn().getResponse();
        long id = objectMapper.readTree(response.getContentAsString()).get("id").asLong();

        assertThat(id).as("ids continue after the seeded ones").isGreaterThan(LAST_SEEDED_ID);
        assertThat(response.getHeader("Location")).endsWith(PRODUCTS + "/" + id);
        perform(get(PRODUCTS + "/" + id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Comet Feather Wand"))
                .andExpect(jsonPath("$.price").value(12.50))
                .andExpect(jsonPath("$.categoryId").value(1));
        perform(get(PRODUCTS))
                .andExpect(jsonPath("$.totalElements").value(6));
    }

    @Test
    void createProduct_returns409ForDuplicateNameInCategory() throws Exception {
        postJson(body("Nebula Catnip", "5.00", 2))
                .andExpect(status().isConflict())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value(ERRORS + "conflict"))
                .andExpect(jsonPath("$.title").value("Resource conflict"))
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.detail").value("A product with this name already exists in category 2."))
                .andExpect(jsonPath("$.instance").value(PRODUCTS));

        perform(get(PRODUCTS)).andExpect(jsonPath("$.totalElements").value(5));
    }

    @Test
    void createProduct_returns400ForUnknownCategory() throws Exception {
        postJson(body("Lost Toy", "1.00", 99))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.type").value(ERRORS + "validation"))
                .andExpect(jsonPath("$.detail").value("Category with id 99 does not exist."));
    }

    // ---- update ----

    @Test
    void updateProduct_replacesStoredProduct() throws Exception {
        long id = createProduct("Meteor Mouse", 1);

        putJson(PRODUCTS + "/" + id, body("Meteor Mouse Deluxe", "15.00", 3))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.name").value("Meteor Mouse Deluxe"));

        perform(get(PRODUCTS + "/" + id))
                .andExpect(jsonPath("$.name").value("Meteor Mouse Deluxe"))
                .andExpect(jsonPath("$.price").value(15.00))
                .andExpect(jsonPath("$.categoryId").value(3));
    }

    @Test
    void updateProduct_returns409AndKeepsProductWhenNameIsTaken() throws Exception {
        long id = createProduct("Meteor Mouse", 2);

        putJson(PRODUCTS + "/" + id, body("Nebula Catnip", "5.00", 2))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.type").value(ERRORS + "conflict"))
                .andExpect(jsonPath("$.instance").value(PRODUCTS + "/" + id));

        perform(get(PRODUCTS + "/" + id))
                .andExpect(jsonPath("$.name").value("Meteor Mouse"));
    }

    @Test
    void updateProduct_returns404ForUnknownId() throws Exception {
        putJson(PRODUCTS + "/999", body("Ghost Toy", "1.00", 1))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Product with id 999 not found."));
    }

    // ---- delete ----

    @Test
    void deleteProduct_removesProductFromDatabase() throws Exception {
        long id = createProduct("Meteor Mouse", 1);

        perform(delete(PRODUCTS + "/" + id)).andExpect(status().isNoContent());

        perform(get(PRODUCTS + "/" + id)).andExpect(status().isNotFound());
        perform(delete(PRODUCTS + "/" + id)).andExpect(status().isNotFound());
    }

    // ---- security ----

    @Test
    void requestWithoutCredentials_returns401AndDoesNotTouchTheDatabase() throws Exception {
        mockMvc.perform(post(PRODUCTS)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body("Sneaky Toy", "1.00", 1))))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value(ERRORS + "unauthorized"))
                .andExpect(jsonPath("$.instance").value(PRODUCTS));

        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM products", Long.class)).isEqualTo(5);
    }

    @Test
    void requestWithJwt_createsAndReadsProduct() throws Exception {
        String json = mockMvc.perform(post(PRODUCTS)
                        .with(jwt().jwt(token -> token.subject("cosmo-cat-42")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body("Orbit Yarn Ball", "3.20", 1))))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        long id = objectMapper.readTree(json).get("id").asLong();

        mockMvc.perform(get(PRODUCTS + "/" + id).with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Orbit Yarn Ball"));
    }
}
