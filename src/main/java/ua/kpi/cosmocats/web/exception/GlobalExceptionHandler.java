package ua.kpi.cosmocats.web.exception;

import java.net.URI;
import java.util.Comparator;
import java.util.List;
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
import org.springframework.validation.FieldError;
import org.springframework.validation.method.ParameterErrors;
import org.springframework.validation.method.ParameterValidationResult;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;
import ua.kpi.cosmocats.service.exception.ProductNotFoundException;

/**
 * Turns exceptions into RFC 9457 problem details (application/problem+json).
 *
 * <p>Extends {@link ResponseEntityExceptionHandler} so that standard Spring MVC errors
 * (405, 415, unknown route, ...) are also answered with a problem detail.
 */
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    /** Invalid request body: one sentence per field error, e.g. "Field 'price' must be greater than 0." */
    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        String detail = describeFieldErrors(ex.getBindingResult().getFieldErrors());
        return problem(ex, ProblemType.VALIDATION, HttpStatus.BAD_REQUEST, detail, headers, request);
    }

    /** Invalid query or path parameters, e.g. size=500. */
    @Override
    protected ResponseEntity<Object> handleHandlerMethodValidationException(
            HandlerMethodValidationException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        String detail = ex.getParameterValidationResults().stream()
                .sorted(Comparator.comparing(GlobalExceptionHandler::parameterName))
                .map(GlobalExceptionHandler::describeParameterErrors)
                .collect(Collectors.joining(" "));
        return problem(ex, ProblemType.VALIDATION, HttpStatus.BAD_REQUEST, detail, headers, request);
    }

    /** A parameter that cannot be converted, e.g. page=abc or /api/products/xyz. */
    @Override
    protected ResponseEntity<Object> handleTypeMismatch(
            TypeMismatchException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        String detail = "Parameter '%s' has an invalid value '%s'.".formatted(ex.getPropertyName(), ex.getValue());
        return problem(ex, ProblemType.VALIDATION, HttpStatus.BAD_REQUEST, detail, headers, request);
    }

    @Override
    protected ResponseEntity<Object> handleHttpMessageNotReadable(
            HttpMessageNotReadableException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        String detail = "Request body is missing or is not valid JSON.";
        return problem(ex, ProblemType.MALFORMED_REQUEST, HttpStatus.BAD_REQUEST, detail, headers, request);
    }

    @ExceptionHandler(ProductNotFoundException.class)
    public ResponseEntity<Object> handleProductNotFound(ProductNotFoundException ex, WebRequest request) {
        return problem(ex, ProblemType.NOT_FOUND, HttpStatus.NOT_FOUND, ex.getMessage(), new HttpHeaders(), request);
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
        ProblemDetail body = ProblemDetail.forStatusAndDetail(status, detail);
        body.setType(type.uri());
        body.setTitle(type.title());
        body.setInstance(requestPath(request));
        return handleExceptionInternal(ex, body, headers, status, request);
    }

    private static String describeFieldErrors(List<FieldError> errors) {
        return errors.stream()
                .sorted(Comparator.comparing(FieldError::getField))
                .map(error -> "Field '%s' %s.".formatted(error.getField(), error.getDefaultMessage()))
                .collect(Collectors.joining(" "));
    }

    private static String describeParameterErrors(ParameterValidationResult result) {
        if (result instanceof ParameterErrors errors) {
            return describeFieldErrors(errors.getFieldErrors());
        }
        String name = parameterName(result);
        return result.getResolvableErrors().stream()
                .map(MessageSourceResolvable::getDefaultMessage)
                .map(message -> "Parameter '%s' %s.".formatted(name, message))
                .collect(Collectors.joining(" "));
    }

    private static String parameterName(ParameterValidationResult result) {
        String name = result.getMethodParameter().getParameterName();
        return name != null ? name : "arg" + result.getMethodParameter().getParameterIndex();
    }

    private static URI requestPath(WebRequest request) {
        if (request instanceof ServletWebRequest servletRequest) {
            return URI.create(servletRequest.getRequest().getRequestURI());
        }
        return null;
    }
}
