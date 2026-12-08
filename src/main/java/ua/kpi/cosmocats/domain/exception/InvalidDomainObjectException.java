package ua.kpi.cosmocats.domain.exception;

/**
 * Thrown when a domain object would be created in a state that breaks its invariants.
 */
public class InvalidDomainObjectException extends RuntimeException {

    public InvalidDomainObjectException(String message) {
        super(message);
    }

    public static void require(boolean condition, String message) {
        if (!condition) {
            throw new InvalidDomainObjectException(message);
        }
    }
}
