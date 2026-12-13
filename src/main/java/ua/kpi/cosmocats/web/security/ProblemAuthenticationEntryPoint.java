package ua.kpi.cosmocats.web.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationServiceException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import ua.kpi.cosmocats.web.exception.ProblemType;

/**
 * Answers every failed authentication with an RFC 9457 problem detail:
 * 401 {@code unauthorized} for no credentials, an invalid or expired bearer token or an invalid
 * API key; 503 {@code authentication-unavailable} when a token cannot be checked at all because
 * the authorization server (its JWK set) cannot be reached.
 *
 * <p>The detail only says which credential was rejected; it never repeats the token, the key or
 * the token validator's own message.
 */
public class ProblemAuthenticationEntryPoint implements AuthenticationEntryPoint {

    static final String MISSING_CREDENTIALS = "Send a bearer access token in the Authorization header "
            + "or a valid API key in the " + ApiKeyAuthenticationFilter.HEADER + " header.";
    static final String INVALID_TOKEN = "The bearer access token is invalid or has expired.";
    static final String INVALID_API_KEY = "The " + ApiKeyAuthenticationFilter.HEADER
            + " header does not contain a valid API key.";
    static final String SERVICE_UNAVAILABLE = "The access token cannot be checked right now. "
            + "Please try again later.";

    private static final Logger log = LoggerFactory.getLogger(ProblemAuthenticationEntryPoint.class);

    private static final String BEARER_CHALLENGE = "Bearer";
    private static final String INVALID_TOKEN_CHALLENGE = "Bearer error=\"invalid_token\"";

    private final ProblemResponseWriter writer;

    public ProblemAuthenticationEntryPoint(ProblemResponseWriter writer) {
        this.writer = writer;
    }

    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response,
                         AuthenticationException exception) throws IOException {
        if (exception instanceof AuthenticationServiceException) {
            // Not the client's fault: e.g. the JWK set could not be fetched. The message names the
            // JWK set URI, never the token.
            log.error("Bearer token could not be verified: {}", exception.getMessage());
            writer.write(request, response, ProblemType.AUTHENTICATION_UNAVAILABLE, HttpStatus.SERVICE_UNAVAILABLE,
                    SERVICE_UNAVAILABLE);
            return;
        }
        String detail = MISSING_CREDENTIALS;
        String challenge = BEARER_CHALLENGE;
        if (exception instanceof InvalidApiKeyException) {
            detail = INVALID_API_KEY;
        } else if (exception instanceof OAuth2AuthenticationException) {
            detail = INVALID_TOKEN;
            challenge = INVALID_TOKEN_CHALLENGE;
        }
        // RFC 9110: a 401 response must name the authentication scheme it expects.
        response.setHeader(HttpHeaders.WWW_AUTHENTICATE, challenge);
        writer.write(request, response, ProblemType.UNAUTHORIZED, HttpStatus.UNAUTHORIZED, detail);
    }
}
