package ua.kpi.cosmocats.web.security;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.converter.json.Jackson2ObjectMapperBuilder;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AuthenticationServiceException;
import org.springframework.security.authentication.InsufficientAuthenticationException;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;

/**
 * Unit test of the RFC 9457 answers for 401 (entry point) and 403 (access denied handler).
 */
class SecurityProblemHandlersTest {

    private final ObjectMapper objectMapper = Jackson2ObjectMapperBuilder.json().build();
    private final ProblemResponseWriter writer = new ProblemResponseWriter(objectMapper);
    private final ProblemAuthenticationEntryPoint entryPoint = new ProblemAuthenticationEntryPoint(writer);
    private final ProblemAccessDeniedHandler accessDeniedHandler = new ProblemAccessDeniedHandler(writer);
    private final MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/products/1");
    private final MockHttpServletResponse response = new MockHttpServletResponse();

    private JsonNode body() throws Exception {
        assertThat(response.getContentType()).isEqualTo(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        return objectMapper.readTree(response.getContentAsByteArray());
    }

    private void assertProblem(JsonNode body, int status, String type, String title, String detail) {
        assertThat(response.getStatus()).isEqualTo(status);
        assertThat(body.get("type").asText()).isEqualTo("https://cosmo-cats.market/errors/" + type);
        assertThat(body.get("title").asText()).isEqualTo(title);
        assertThat(body.get("status").asInt()).isEqualTo(status);
        assertThat(body.get("detail").asText()).isEqualTo(detail);
        assertThat(body.get("instance").asText()).isEqualTo("/api/products/1");
    }

    @Test
    void missingCredentials_givesUnauthorizedProblemWithBearerChallenge() throws Exception {
        entryPoint.commence(request, response, new InsufficientAuthenticationException("Full authentication"));

        assertProblem(body(), 401, "unauthorized", "Authentication required",
                ProblemAuthenticationEntryPoint.MISSING_CREDENTIALS);
        assertThat(response.getHeader(HttpHeaders.WWW_AUTHENTICATE)).isEqualTo("Bearer");
    }

    @Test
    void invalidBearerToken_givesInvalidTokenDetailWithoutTheValidatorMessage() throws Exception {
        entryPoint.commence(request, response, new InvalidBearerTokenException("Jwt expired at 2026-01-01"));

        JsonNode body = body();
        assertProblem(body, 401, "unauthorized", "Authentication required",
                ProblemAuthenticationEntryPoint.INVALID_TOKEN);
        assertThat(body.toString()).doesNotContain("Jwt expired");
        assertThat(response.getHeader(HttpHeaders.WWW_AUTHENTICATE)).isEqualTo("Bearer error=\"invalid_token\"");
    }

    @Test
    void invalidApiKey_givesInvalidApiKeyDetail() throws Exception {
        entryPoint.commence(request, response, new InvalidApiKeyException());

        assertProblem(body(), 401, "unauthorized", "Authentication required",
                ProblemAuthenticationEntryPoint.INVALID_API_KEY);
    }

    @Test
    void authenticationServiceFailure_givesServiceUnavailableProblemWithoutChallenge() throws Exception {
        entryPoint.commence(request, response, new AuthenticationServiceException(
                "An error occurred while attempting to decode the Jwt: Connection refused"));

        JsonNode body = body();
        assertProblem(body, 503, "authentication-unavailable", "Authentication service unavailable",
                ProblemAuthenticationEntryPoint.SERVICE_UNAVAILABLE);
        assertThat(body.toString()).doesNotContain("Connection refused");
        assertThat(response.getHeader(HttpHeaders.WWW_AUTHENTICATE)).isNull();
    }

    @Test
    void accessDenied_givesForbiddenProblem() throws Exception {
        accessDeniedHandler.handle(request, response, new AccessDeniedException("Access Denied"));

        assertProblem(body(), 403, "forbidden", "Access denied", ProblemAccessDeniedHandler.DETAIL);
        assertThat(body().has("properties")).isFalse();
    }
}
