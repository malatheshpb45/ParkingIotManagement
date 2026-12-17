package exception;

/**
 * Unchecked exception thrown when vehicle input data fails validation.
 * // OOP: Custom Unchecked Exception (extends RuntimeException)
 */
public class InvalidVehicleException extends RuntimeException {

    public InvalidVehicleException(String message) {
        super(message);
    }
}
