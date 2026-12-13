package ua.kpi.cosmocats.web.security;

import org.springframework.security.core.AuthenticationException;

/**
 * The request carried an {@code X-API-KEY} header whose value is not the configured key.
 * The message is fixed: the rejected key is never part of it.
 */
public class InvalidApiKeyException extends AuthenticationException {

    public InvalidApiKeyException() {
        super("Invalid API key");
    }
}
