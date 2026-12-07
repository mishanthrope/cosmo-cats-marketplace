package ua.kpi.cosmocats.service.exception;

public class ProductNotFoundException extends RuntimeException {

    private static final String MESSAGE = "Product with id %d not found.";

    public ProductNotFoundException(Long id) {
        super(MESSAGE.formatted(id));
    }
}
