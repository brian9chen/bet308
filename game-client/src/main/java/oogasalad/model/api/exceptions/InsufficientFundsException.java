package oogasalad.model.api.exceptions;

/**
 * Indicates an attempt to overdraw an actor's available monetary pool.
 *
 * @author Michael Setji
 */
public class InsufficientFundsException extends RuntimeException {

    /**
     * Initializes the exception context.
     *
     * @param message describes the failure condition.
     */
    public InsufficientFundsException(String message) {
        super(message);
    }
}
