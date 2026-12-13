package ua.kpi.cosmocats.web;

import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import ua.kpi.cosmocats.config.SecurityConfiguration;
import ua.kpi.cosmocats.service.ProductService;
import ua.kpi.cosmocats.web.mapper.ProductMapper;

/**
 * The real JWT decoder with a JWK set URI nobody listens on (as when Keycloak is down): the app
 * starts anyway, and a well-formed bearer token is answered with a 503 problem detail instead of a
 * bare 500, while the API key still works.
 */
@WebMvcTest(ProductController.class)
@Import({ProductMapper.class, SecurityConfiguration.class})
@TestPropertySource(properties =
        "spring.security.oauth2.resourceserver.jwt.jwk-set-uri=http://127.0.0.1:9/realms/cosmo-cats/certs")
class AuthorizationServerUnavailableIT {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ProductService productService;

    /** A syntactically valid RS256 JWT: the decoder has to fetch the JWK set to check it. */
    private static String wellFormedJwt() {
        Base64.Encoder encoder = Base64.getUrlEncoder().withoutPadding();
        String header = encoder.encodeToString("{\"alg\":\"RS256\",\"kid\":\"k1\"}".getBytes(StandardCharsets.UTF_8));
        String payload = encoder.encodeToString("{\"sub\":\"cosmo-cat\"}".getBytes(StandardCharsets.UTF_8));
        String signature = encoder.encodeToString(new byte[256]);
        return header + "." + payload + "." + signature;
    }

    @Test
    void bearerToken_whenJwkSetCannotBeFetched_returns503Problem() throws Exception {
        mockMvc.perform(get("/api/products").header(HttpHeaders.AUTHORIZATION, "Bearer " + wellFormedJwt()))
                .andExpect(status().isServiceUnavailable())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("https://cosmo-cats.market/errors/authentication-unavailable"))
                .andExpect(jsonPath("$.title").value("Authentication service unavailable"))
                .andExpect(jsonPath("$.status").value(503))
                .andExpect(jsonPath("$.instance").value("/api/products"))
                .andExpect(header().doesNotExist(HttpHeaders.WWW_AUTHENTICATE));
        verifyNoInteractions(productService);
    }
}
