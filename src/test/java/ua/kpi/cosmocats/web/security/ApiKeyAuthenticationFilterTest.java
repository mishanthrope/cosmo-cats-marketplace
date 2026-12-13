package ua.kpi.cosmocats.web.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.same;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import jakarta.servlet.FilterChain;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.AuthenticationEntryPoint;

/**
 * Unit test of the X-API-KEY filter: header absent, valid and invalid.
 */
class ApiKeyAuthenticationFilterTest {

    private static final String KEY = "test-api-key-123";

    private final AuthenticationEntryPoint entryPoint = mock(AuthenticationEntryPoint.class);
    private final ApiKeyAuthenticationFilter filter = new ApiKeyAuthenticationFilter(KEY, entryPoint);
    private final MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/products");
    private final MockHttpServletResponse response = new MockHttpServletResponse();

    /** Remembers the authentication the next filters would see. */
    private final AtomicReference<Authentication> seenByChain = new AtomicReference<>();
    private final FilterChain chain = mock(FilterChain.class, invocation -> {
        seenByChain.set(SecurityContextHolder.getContext().getAuthentication());
        return null;
    });

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void headerAbsent_continuesWithoutAuthenticating() throws Exception {
        filter.doFilter(request, response, chain);

        verify(chain).doFilter(request, response);
        assertThat(seenByChain.get()).isNull();
        verifyNoInteractions(entryPoint);
    }

    @Test
    void validKey_authenticatesApiClientAndContinues() throws Exception {
        request.addHeader(ApiKeyAuthenticationFilter.HEADER, KEY);

        filter.doFilter(request, response, chain);

        verify(chain).doFilter(request, response);
        Authentication authentication = seenByChain.get();
        assertThat(authentication).isNotNull();
        assertThat(authentication.isAuthenticated()).isTrue();
        assertThat(authentication.getName()).isEqualTo("api-key-client");
        assertThat(authentication.getCredentials()).as("the key is not kept in memory").isNull();
        assertThat(authentication.getAuthorities()).extracting(GrantedAuthority::getAuthority)
                .containsExactly("ROLE_API_CLIENT");
        verifyNoInteractions(entryPoint);
    }

    @Test
    void invalidKey_stopsTheChainThroughTheEntryPoint() throws Exception {
        request.addHeader(ApiKeyAuthenticationFilter.HEADER, "wrong-key");

        filter.doFilter(request, response, chain);

        ArgumentCaptor<AuthenticationException> exception = ArgumentCaptor.forClass(AuthenticationException.class);
        verify(entryPoint).commence(same(request), same(response), exception.capture());
        assertThat(exception.getValue()).isInstanceOf(InvalidApiKeyException.class);
        assertThat(exception.getValue().getMessage()).doesNotContain("wrong-key");
        verifyNoInteractions(chain);
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
    }

    @Test
    void keyThatOnlyStartsWithTheValidOne_isInvalid() throws Exception {
        request.addHeader(ApiKeyAuthenticationFilter.HEADER, KEY + "x");

        filter.doFilter(request, response, chain);

        verify(entryPoint).commence(any(HttpServletRequest.class), any(HttpServletResponse.class),
                any(InvalidApiKeyException.class));
        verifyNoInteractions(chain);
    }

    @Test
    void emptyHeader_isInvalid() throws Exception {
        request.addHeader(ApiKeyAuthenticationFilter.HEADER, "");

        filter.doFilter(request, response, chain);

        verify(entryPoint).commence(any(HttpServletRequest.class), any(HttpServletResponse.class),
                any(InvalidApiKeyException.class));
        verifyNoInteractions(chain);
    }

    @Test
    void blankConfiguredKey_isRejectedAtStartup() {
        assertThatIllegalArgumentException().isThrownBy(() -> new ApiKeyAuthenticationFilter(" ", entryPoint));
    }
}
