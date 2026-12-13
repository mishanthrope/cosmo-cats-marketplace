package ua.kpi.cosmocats.domain.exception;

/**
 * Thrown when a product would get the same name as another product of its category.
 */
public class DuplicateProductNameException extends RuntimeException {

    private static final String MESSAGE = "A product with this name already exists in category %d.";

    public DuplicateProductNameException(Long categoryId, Throwable cause) {
        super(MESSAGE.formatted(categoryId), cause);
    }
}
