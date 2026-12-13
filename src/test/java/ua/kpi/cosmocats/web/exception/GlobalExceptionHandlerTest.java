package ua.kpi.cosmocats.web.exception;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.TypeMismatchException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.context.request.WebRequest;
import ua.kpi.cosmocats.service.exception.ProductNotFoundException;

/**
 * Branches of the handler that MockMvc requests cannot reach through ProductController
 * (other target types of a type mismatch, a non-servlet request).
 */
class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();
    private final WebRequest request = new ServletWebRequest(new MockHttpServletRequest("GET", "/api/products"));

    private ProblemDetail typeMismatch(Class<?> requiredType) {
        TypeMismatchException ex = new TypeMismatchException("raw-input", requiredType);
        ex.initPropertyName("param");
        ResponseEntity<Object> response =
                handler.handleTypeMismatch(ex, new HttpHeaders(), HttpStatus.BAD_REQUEST, request);
        assertThat(response).isNotNull();
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        return (ProblemDetail) response.getBody();
    }

    @Test
    void typeMismatch_namesDecimalTypesAsNumber() {
        ProblemDetail body = typeMismatch(Double.class);

        assertThat(body.getDetail()).isEqualTo("Parameter 'param' must be a valid number.");
        assertThat(body.getProperties()).containsEntry("errors",
                List.of(new ValidationError("param", "must be a valid number")));
    }

    @Test
    void typeMismatch_namesPrimitiveIntegerTypesAsInteger() {
        assertThat(typeMismatch(long.class).getDetail()).isEqualTo("Parameter 'param' must be a valid integer.");
    }

    @Test
    void typeMismatch_usesLowercaseSimpleNameForOtherTypes() {
        assertThat(typeMismatch(Boolean.class).getDetail()).isEqualTo("Parameter 'param' must be a valid boolean.");
    }

    @Test
    void typeMismatch_fallsBackToValueWhenTypeIsUnknown() {
        ProblemDetail body = typeMismatch(null);

        assertThat(body.getDetail()).isEqualTo("Parameter 'param' must be a valid value.");
        assertThat(body.getDetail()).doesNotContain("raw-input");
        assertThat(body.getType()).isEqualTo(ProblemType.VALIDATION.uri());
        assertThat(body.getInstance()).hasToString("/api/products");
    }

    @Test
    void problem_hasNoInstanceForNonServletRequest() {
        ResponseEntity<Object> response =
                handler.handleProductNotFound(new ProductNotFoundException(5L), mock(WebRequest.class));

        ProblemDetail body = (ProblemDetail) response.getBody();
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(body.getTitle()).isEqualTo("Resource not found");
        assertThat(body.getDetail()).isEqualTo("Product with id 5 not found.");
        assertThat(body.getInstance()).isNull();
    }

    @Test
    void problemTypes_haveStableUrisAndTitles() {
        assertThat(ProblemType.INTERNAL.uri()).hasToString("https://cosmo-cats.market/errors/internal");
        assertThat(ProblemType.METHOD_NOT_ALLOWED.title()).isEqualTo("Method not allowed");
    }
}
