package ua.kpi.cosmocats.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.ObjectPostProcessor;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.server.resource.web.authentication.BearerTokenAuthenticationFilter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.AuthenticationEntryPointFailureHandler;
import ua.kpi.cosmocats.web.security.ApiKeyAuthenticationFilter;
import ua.kpi.cosmocats.web.security.ProblemAccessDeniedHandler;
import ua.kpi.cosmocats.web.security.ProblemAuthenticationEntryPoint;
import ua.kpi.cosmocats.web.security.ProblemResponseWriter;

/**
 * Security of the API: an OAuth 2.0 resource server that accepts Bearer JWTs, plus an API key
 * for machine clients.
 *
 * <p>Filter order: ... -> {@link ApiKeyAuthenticationFilter} -> {@link BearerTokenAuthenticationFilter}
 * -> ... -> AuthorizationFilter. Every {@code /api/**} request needs one valid credential: a JWT
 * signed by the authorization server (issuer, JWK set URI and audience come from
 * {@code spring.security.oauth2.resourceserver.jwt.*}) or the configured API key. Any other path
 * is denied. Errors are RFC 9457 problem details, like the rest of the API.
 *
 * <p>The filter is created here instead of being a {@code @Component}: Spring Boot would otherwise
 * also register it as a plain servlet filter outside the security chain.
 */
@Configuration(proxyBeanMethods = false)
@EnableWebSecurity
public class SecurityConfiguration {

    @Bean
    ProblemResponseWriter problemResponseWriter(ObjectMapper objectMapper) {
        return new ProblemResponseWriter(objectMapper);
    }

    @Bean
    ProblemAuthenticationEntryPoint problemAuthenticationEntryPoint(ProblemResponseWriter writer) {
        return new ProblemAuthenticationEntryPoint(writer);
    }

    @Bean
    ProblemAccessDeniedHandler problemAccessDeniedHandler(ProblemResponseWriter writer) {
        return new ProblemAccessDeniedHandler(writer);
    }

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http,
                                            ProblemAuthenticationEntryPoint authenticationEntryPoint,
                                            ProblemAccessDeniedHandler accessDeniedHandler,
                                            @Value("${cosmo-cats.security.api-key}") String apiKey)
            throws Exception {
        ApiKeyAuthenticationFilter apiKeyFilter = new ApiKeyAuthenticationFilter(apiKey, authenticationEntryPoint);
        http
                // A stateless token API: no session, no cookies, so no CSRF risk.
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .httpBasic(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .requestCache(AbstractHttpConfigurer::disable)
                .authorizeHttpRequests(authorize -> authorize
                        .requestMatchers("/error").permitAll()
                        .requestMatchers("/api/**").authenticated()
                        .anyRequest().denyAll())
                .addFilterBefore(apiKeyFilter, BearerTokenAuthenticationFilter.class)
                .oauth2ResourceServer(resourceServer -> resourceServer
                        .authenticationEntryPoint(authenticationEntryPoint)
                        .accessDeniedHandler(accessDeniedHandler)
                        .withObjectPostProcessor(answerUnavailableAuthorizationServer(authenticationEntryPoint))
                        .jwt(Customizer.withDefaults()))
                .exceptionHandling(exceptions -> exceptions
                        .authenticationEntryPoint(authenticationEntryPoint)
                        .accessDeniedHandler(accessDeniedHandler));
        return http.build();
    }

    /**
     * By default the bearer-token filter rethrows an AuthenticationServiceException (for example the
     * JWK set cannot be fetched because the authorization server is down), which ends as a bare 500.
     * Handing it to the entry point instead answers with a 503 problem detail.
     */
    private static ObjectPostProcessor<BearerTokenAuthenticationFilter> answerUnavailableAuthorizationServer(
            ProblemAuthenticationEntryPoint authenticationEntryPoint) {
        return new ObjectPostProcessor<>() {
            @Override
            public <O extends BearerTokenAuthenticationFilter> O postProcess(O filter) {
                AuthenticationEntryPointFailureHandler failureHandler =
                        new AuthenticationEntryPointFailureHandler(authenticationEntryPoint);
                failureHandler.setRethrowAuthenticationServiceException(false);
                filter.setAuthenticationFailureHandler(failureHandler);
                return filter;
            }
        };
    }
}
