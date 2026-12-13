package ua.kpi.cosmocats.web.exception;

import java.math.BigInteger;
import java.net.URI;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.TypeMismatchException;
import org.springframework.context.MessageSourceResolvable;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.util.ClassUtils;
import org.springframework.validation.FieldError;
import org.springframework.validation.method.ParameterErrors;
import org.springframework.validation.method.ParameterValidationResult;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;
import org.springframework.web.servlet.resource.NoResourceFoundException;
import ua.kpi.cosmocats.domain.exception.DuplicateProductNameException;
import ua.kpi.cosmocats.domain.exception.InvalidDomainObjectException;
import ua.kpi.cosmocats.service.exception.ProductNotFoundException;
import ua.kpi.cosmocats.service.exception.UnknownCategoryException;

/**
 * Turns exceptions into RFC 9457 problem details (application/problem+json).
 *
 * <p>Extends {@link ResponseEntityExceptionHandler} so that standard Spring MVC errors
 * (405, 415, unknown route, ...) are also answered with a problem detail.
 */
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    /** RFC 9457 extension property listing every field or parameter that failed validation. */
    private static final String ERRORS_PROPERTY = "errors";

    private static final Set<Class<?>> INTEGER_TYPES =
            Set.of(Byte.class, Short.class, Integer.class, Long.class, BigInteger.class);

    /** Invalid request body: one sentence per field error, e.g. "Field 'price' must be greater than 0." */
    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        List<ValidationError> errors = toValidationErrors(ex.getBindingResult().getFieldErrors());
        return validationProblem(ex, describe("Field", errors), errors, headers, request);
    }

    /** Invalid query or path parameters, e.g. size=500. */
    @Override
    protected ResponseEntity<Object> handleHandlerMethodValidationException(
            HandlerMethodValidationException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        List<ValidationError> errors = new ArrayList<>();
        List<String> sentences = new ArrayList<>();
        ex.getParameterValidationResults().stream()
                .sorted(Comparator.comparing(GlobalExceptionHandler::parameterName))
                .forEach(result -> {
                    List<ValidationError> resultErrors = toValidationErrors(result);
                    errors.addAll(resultErrors);
                    sentences.add(describe(result instanceof ParameterErrors ? "Field" : "Parameter", resultErrors));
                });
        return validationProblem(ex, String.join(" ", sentences), errors, headers, request);
    }

    /** A parameter that cannot be converted, e.g. page=abc or /api/products/xyz. */
    @Override
    protected ResponseEntity<Object> handleTypeMismatch(
            TypeMismatchException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        List<ValidationError> errors = List.of(
                new ValidationError(ex.getPropertyName(), "must be a valid " + typeName(ex.getRequiredType())));
        return validationProblem(ex, describe("Parameter", errors), errors, headers, request);
    }

    @Override
    protected ResponseEntity<Object> handleHttpMessageNotReadable(
            HttpMessageNotReadableException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        String detail = "Request body is missing or is not valid JSON.";
        return problem(ex, ProblemType.MALFORMED_REQUEST, HttpStatus.BAD_REQUEST, detail, headers, request);
    }

    @Override
    protected ResponseEntity<Object> handleHttpRequestMethodNotSupported(
            HttpRequestMethodNotSupportedException ex, HttpHeaders headers, HttpStatusCode status,
            WebRequest request) {
        String detail = "This HTTP method is not supported for the requested resource.";
        return problem(ex, ProblemType.METHOD_NOT_ALLOWED, HttpStatus.METHOD_NOT_ALLOWED, detail, headers, request);
    }

    @Override
    protected ResponseEntity<Object> handleHttpMediaTypeNotSupported(
            HttpMediaTypeNotSupportedException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        String detail = "Request body must be sent as application/json.";
        return problem(ex, ProblemType.UNSUPPORTED_MEDIA_TYPE, HttpStatus.UNSUPPORTED_MEDIA_TYPE, detail,
                headers, request);
    }

    /** A path that no endpoint handles. */
    @Override
    protected ResponseEntity<Object> handleNoResourceFoundException(
            NoResourceFoundException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        String detail = "No resource exists at this path.";
        return problem(ex, ProblemType.NOT_FOUND, HttpStatus.NOT_FOUND, detail, headers, request);
    }

    @ExceptionHandler(ProductNotFoundException.class)
    public ResponseEntity<Object> handleProductNotFound(ProductNotFoundException ex, WebRequest request) {
        return problem(ex, ProblemType.NOT_FOUND, HttpStatus.NOT_FOUND, ex.getMessage(), new HttpHeaders(), request);
    }

    /** A unique constraint in the database was violated, e.g. a second product with the same name in a category. */
    @ExceptionHandler(DuplicateProductNameException.class)
    public ResponseEntity<Object> handleConflict(DuplicateProductNameException ex, WebRequest request) {
        return problem(ex, ProblemType.CONFLICT, HttpStatus.CONFLICT, ex.getMessage(), new HttpHeaders(), request);
    }

    @ExceptionHandler({UnknownCategoryException.class, InvalidDomainObjectException.class})
    public ResponseEntity<Object> handleInvalidData(RuntimeException ex, WebRequest request) {
        return problem(ex, ProblemType.VALIDATION, HttpStatus.BAD_REQUEST, ex.getMessage(), new HttpHeaders(),
                request);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Object> handleUnexpected(Exception ex, WebRequest request) {
        log.error("Unhandled exception", ex);
        String detail = "An unexpected error occurred. Please try again later.";
        return problem(ex, ProblemType.INTERNAL, HttpStatus.INTERNAL_SERVER_ERROR, detail, new HttpHeaders(), request);
    }

    /** Fills in "instance" for every problem detail, including the ones Spring builds itself. */
    @Override
    protected ResponseEntity<Object> handleExceptionInternal(
            Exception ex, Object body, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        ResponseEntity<Object> response = super.handleExceptionInternal(ex, body, headers, status, request);
        if (response != null
                && response.getBody() instanceof ProblemDetail problemDetail
                && problemDetail.getInstance() == null) {
            problemDetail.setInstance(requestPath(request));
        }
        return response;
    }

    private ResponseEntity<Object> problem(Exception ex, ProblemType type, HttpStatus status, String detail,
                                           HttpHeaders headers, WebRequest request) {
        return handleExceptionInternal(ex, problemDetail(type, status, detail, request), headers, status, request);
    }

    private ResponseEntity<Object> validationProblem(Exception ex, String detail, List<ValidationError> errors,
                                                     HttpHeaders headers, WebRequest request) {
        ProblemDetail body = problemDetail(ProblemType.VALIDATION, HttpStatus.BAD_REQUEST, detail, request);
        body.setProperty(ERRORS_PROPERTY, errors);
        return handleExceptionInternal(ex, body, headers, HttpStatus.BAD_REQUEST, request);
    }

    private static ProblemDetail problemDetail(ProblemType type, HttpStatus status, String detail,
                                               WebRequest request) {
        ProblemDetail body = ProblemDetail.forStatusAndDetail(status, detail);
        body.setType(type.uri());
        body.setTitle(type.title());
        body.setInstance(requestPath(request));
        return body;
    }

    private static List<ValidationError> toValidationErrors(List<FieldError> errors) {
        return errors.stream()
                .sorted(Comparator.comparing(FieldError::getField))
                .map(error -> new ValidationError(error.getField(), error.getDefaultMessage()))
                .toList();
    }

    private static List<ValidationError> toValidationErrors(ParameterValidationResult result) {
        if (result instanceof ParameterErrors errors) {
            return toValidationErrors(errors.getFieldErrors());
        }
        String name = parameterName(result);
        return result.getResolvableErrors().stream()
                .map(MessageSourceResolvable::getDefaultMessage)
                .map(message -> new ValidationError(name, message))
                .toList();
    }

    /** One sentence per error, e.g. "Field 'price' must be greater than 0." */
    private static String describe(String kind, List<ValidationError> errors) {
        return errors.stream()
                .map(error -> "%s '%s' %s.".formatted(kind, error.field(), error.message()))
                .collect(Collectors.joining(" "));
    }

    private static String parameterName(ParameterValidationResult result) {
        String name = result.getMethodParameter().getParameterName();
        return name != null ? name : "arg" + result.getMethodParameter().getParameterIndex();
    }

    /** Human-readable name of the expected type; the rejected raw value is never echoed back. */
    private static String typeName(Class<?> type) {
        if (type == null) {
            return "value";
        }
        Class<?> boxed = ClassUtils.resolvePrimitiveIfNecessary(type);
        if (INTEGER_TYPES.contains(boxed)) {
            return "integer";
        }
        if (Number.class.isAssignableFrom(boxed)) {
            return "number";
        }
        return boxed.getSimpleName().toLowerCase();
    }

    private static URI requestPath(WebRequest request) {
        if (request instanceof ServletWebRequest servletRequest) {
            return URI.create(servletRequest.getRequest().getRequestURI());
        }
        return null;
    }
}
