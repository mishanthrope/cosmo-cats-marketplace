package ua.kpi.cosmocats.web.exception;

/**
 * One entry of the "errors" extension property of a validation problem detail.
 */
public record ValidationError(String field, String message) {
}
