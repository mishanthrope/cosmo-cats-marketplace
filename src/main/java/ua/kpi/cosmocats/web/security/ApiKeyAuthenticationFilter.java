package ua.kpi.cosmocats.web.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.context.SecurityContextHolderStrategy;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.util.Assert;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Authenticates machine clients by the {@code X-API-KEY} request header.
 *
 * <ul>
 *   <li>No header: the request goes on unchanged, so bearer-token (JWT) authentication applies.</li>
 *   <li>Header with the configured key: the request is authenticated as {@value #PRINCIPAL}
 *       with the authority {@value #AUTHORITY}.</li>
 *   <li>Header with any other value (also an empty one): the chain stops with 401 through the
 *       {@link AuthenticationEntryPoint}.</li>
 * </ul>
 *
 * <p>Keys are compared in constant time ({@link MessageDigest#isEqual}) on their SHA-256 digests,
 * so neither the content nor the length of the key leaks through timing. The key is never logged
 * and never written to a response.
 */
public class ApiKeyAuthenticationFilter extends OncePerRequestFilter {

    public static final String HEADER = "X-API-KEY";
    public static final String PRINCIPAL = "api-key-client";
    public static final String AUTHORITY = "ROLE_API_CLIENT";

    private final byte[] expectedKeyDigest;
    private final AuthenticationEntryPoint authenticationEntryPoint;
    private final SecurityContextHolderStrategy securityContextHolderStrategy =
            SecurityContextHolder.getContextHolderStrategy();
    private final WebAuthenticationDetailsSource detailsSource = new WebAuthenticationDetailsSource();

    public ApiKeyAuthenticationFilter(String apiKey, AuthenticationEntryPoint authenticationEntryPoint) {
        Assert.hasText(apiKey, "The API key must not be empty");
        Assert.notNull(authenticationEntryPoint, "authenticationEntryPoint must not be null");
        this.expectedKeyDigest = sha256(apiKey);
        this.authenticationEntryPoint = authenticationEntryPoint;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String providedKey = request.getHeader(HEADER);
        if (providedKey == null) {
            chain.doFilter(request, response);
            return;
        }
        if (!MessageDigest.isEqual(expectedKeyDigest, sha256(providedKey))) {
            securityContextHolderStrategy.clearContext();
            authenticationEntryPoint.commence(request, response, new InvalidApiKeyException());
            return;
        }
        UsernamePasswordAuthenticationToken authentication = UsernamePasswordAuthenticationToken.authenticated(
                PRINCIPAL, null, AuthorityUtils.createAuthorityList(AUTHORITY));
        authentication.setDetails(detailsSource.buildDetails(request));
        SecurityContext context = securityContextHolderStrategy.createEmptyContext();
        context.setAuthentication(authentication);
        securityContextHolderStrategy.setContext(context);
        chain.doFilter(request, response);
    }

    private static byte[] sha256(String value) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException e) {
            // Every Java platform must support SHA-256 (MessageDigest javadoc).
            throw new IllegalStateException("SHA-256 is not available", e);
        }
    }
}
