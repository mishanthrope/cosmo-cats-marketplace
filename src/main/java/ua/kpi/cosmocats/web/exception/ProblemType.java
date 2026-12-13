package ua.kpi.cosmocats.web.exception;

import java.net.URI;

/**
 * RFC 9457 problem types used by the API. Each type has a stable URI and a fixed title.
 */
public enum ProblemType {

    VALIDATION("validation", "Validation failed"),
    MALFORMED_REQUEST("malformed-request", "Malformed request"),
    NOT_FOUND("not-found", "Resource not found"),
    CONFLICT("conflict", "Resource conflict"),
    METHOD_NOT_ALLOWED("method-not-allowed", "Method not allowed"),
    UNSUPPORTED_MEDIA_TYPE("unsupported-media-type", "Unsupported media type"),
    UNAUTHORIZED("unauthorized", "Authentication required"),
    FORBIDDEN("forbidden", "Access denied"),
    AUTHENTICATION_UNAVAILABLE("authentication-unavailable", "Authentication service unavailable"),
    INTERNAL("internal", "Internal server error");

    private static final String BASE_URI = "https://cosmo-cats.market/errors/";

    private final URI uri;
    private final String title;

    ProblemType(String slug, String title) {
        this.uri = URI.create(BASE_URI + slug);
        this.title = title;
    }

    public URI uri() {
        return uri;
    }

    public String title() {
        return title;
    }
}
