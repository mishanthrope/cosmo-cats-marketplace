package ua.kpi.cosmocats.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultMatcher;
import ua.kpi.cosmocats.config.SecurityConfiguration;
import ua.kpi.cosmocats.domain.Product;
import ua.kpi.cosmocats.service.PageResult;
import ua.kpi.cosmocats.service.ProductService;
import ua.kpi.cosmocats.web.mapper.ProductMapper;
import ua.kpi.cosmocats.web.security.ApiKeyAuthenticationFilter;

/**
 * Authentication and authorization of the API through the real security filter chain
 * (SecurityConfiguration): Bearer JWT (mock JWT, as the lab asks), the X-API-KEY filter, and the
 * RFC 9457 answers for 401 and 403. The service is mocked.
 */
@WebMvcTest(ProductController.class)
@Import({ProductMapper.class, SecurityConfiguration.class})
class ProductSecurityIT {

    private static final String PRODUCTS = "/api/products";
    private static final String ERRORS = "https://cosmo-cats.market/errors/";
    private static final String WRONG_KEY = "not-the-key-3f9c1a";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ProductService productService;

    @Value("${cosmo-cats.security.api-key}")
    private String apiKey;

    private void givenOneProduct() {
        Product product = new Product(1L, "Nebula Catnip", "Catnip from the Orion Nebula.",
                new BigDecimal("7.50"), 500, 2L);
        when(productService.getProducts(0, 10)).thenReturn(new PageResult<>(List.of(product), 0, 10, 1));
    }

    private static ResultMatcher problem(int status, String type, String title, String detail, String instance) {
        List<ResultMatcher> matchers = List.of(
                status().is(status),
                content().contentType(MediaType.APPLICATION_PROBLEM_JSON),
                jsonPath("$.type").value(ERRORS + type),
                jsonPath("$.title").value(title),
                jsonPath("$.status").value(status),
                jsonPath("$.detail").value(detail),
                jsonPath("$.instance").value(instance));
        return result -> {
            for (ResultMatcher matcher : matchers) {
                matcher.match(result);
            }
        };
    }

    private static ResultMatcher unauthorized(String detail, String instance) {
        return problem(401, "unauthorized", "Authentication required", detail, instance);
    }

    // ---------- no credentials ----------

    @Test
    void noCredentials_returns401Problem() throws Exception {
        mockMvc.perform(get(PRODUCTS))
                .andExpect(unauthorized("Send a bearer access token in the Authorization header "
                        + "or a valid API key in the X-API-KEY header.", PRODUCTS))
                .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, "Bearer"));
        verifyNoInteractions(productService);
    }

    @Test
    void noCredentials_onUnknownApiPath_returns401InsteadOf404() throws Exception {
        mockMvc.perform(get("/api/unknown"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.type").value(ERRORS + "unauthorized"));
    }

    // ---------- Bearer JWT ----------

    @Test
    void validJwt_returns200() throws Exception {
        givenOneProduct();

        mockMvc.perform(get(PRODUCTS).with(jwt().jwt(token -> token.subject("cosmo-cat-42"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].name").value("Nebula Catnip"));
    }

    @Test
    void validJwt_canWriteWithoutCsrfToken() throws Exception {
        Product created = new Product(7L, "Orbit Yarn Ball", "Rolls in zero gravity.", new BigDecimal("3.20"), 8, 1L);
        when(productService.createProduct(any())).thenReturn(created);

        mockMvc.perform(post(PRODUCTS).with(jwt())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "Orbit Yarn Ball", "description": "Rolls in zero gravity.",
                                 "price": 3.20, "stockQuantity": 8, "categoryId": 1}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(7));
    }

    @Test
    void malformedBearerToken_returns401ProblemWithInvalidTokenChallenge() throws Exception {
        mockMvc.perform(get(PRODUCTS).header(HttpHeaders.AUTHORIZATION, "Bearer not-a-jwt"))
                .andExpect(unauthorized("The bearer access token is invalid or has expired.", PRODUCTS))
                .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, "Bearer error=\"invalid_token\""))
                .andExpect(content().string(not(containsString("not-a-jwt"))));
        verifyNoInteractions(productService);
    }

    @Test
    void responsesDoNotCreateASession() throws Exception {
        givenOneProduct();

        MockHttpServletResponse response = mockMvc.perform(get(PRODUCTS).with(jwt()))
                .andExpect(status().isOk())
                .andReturn().getResponse();

        assertThat(response.getHeader(HttpHeaders.SET_COOKIE)).isNull();
    }

    // ---------- X-API-KEY ----------

    @Test
    void validApiKey_returns200() throws Exception {
        givenOneProduct();

        mockMvc.perform(get(PRODUCTS).header(ApiKeyAuthenticationFilter.HEADER, apiKey))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1));
    }

    @Test
    void invalidApiKey_returns401ProblemAndDoesNotEchoTheKey() throws Exception {
        MockHttpServletResponse response = mockMvc.perform(get(PRODUCTS)
                        .header(ApiKeyAuthenticationFilter.HEADER, WRONG_KEY))
                .andExpect(unauthorized("The X-API-KEY header does not contain a valid API key.", PRODUCTS))
                .andReturn().getResponse();

        assertThat(response.getContentAsString()).doesNotContain(WRONG_KEY).doesNotContain(apiKey);
        for (String name : response.getHeaderNames()) {
            assertThat(response.getHeaders(name)).allSatisfy(value -> assertThat(value).doesNotContain(WRONG_KEY));
        }
        verifyNoInteractions(productService);
    }

    @Test
    void emptyApiKey_returns401Problem() throws Exception {
        mockMvc.perform(get(PRODUCTS).header(ApiKeyAuthenticationFilter.HEADER, ""))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.type").value(ERRORS + "unauthorized"));
        verifyNoInteractions(productService);
    }

    @Test
    void invalidApiKey_isRejectedEvenWithAValidJwt() throws Exception {
        mockMvc.perform(get(PRODUCTS).with(jwt()).header(ApiKeyAuthenticationFilter.HEADER, WRONG_KEY))
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(productService);
    }

    // ---------- authorization ----------

    @Test
    void authenticatedCaller_outsideTheApi_gets403Problem() throws Exception {
        mockMvc.perform(get("/internal/status").with(jwt()))
                .andExpect(problem(403, "forbidden", "Access denied",
                        "You are not allowed to access this resource.", "/internal/status"));
    }

    @Test
    void anonymousCaller_outsideTheApi_gets401Problem() throws Exception {
        mockMvc.perform(get("/internal/status"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.type").value(ERRORS + "unauthorized"));
    }
}
