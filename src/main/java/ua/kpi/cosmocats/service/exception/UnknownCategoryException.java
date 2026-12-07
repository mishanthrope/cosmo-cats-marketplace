package ua.kpi.cosmocats.service.exception;

public class UnknownCategoryException extends RuntimeException {

    private static final String MESSAGE = "Category with id %d does not exist.";

    public UnknownCategoryException(Long id) {
        super(MESSAGE.formatted(id));
    }
}
