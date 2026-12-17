package exception;

/**
 * Checked exception thrown when no compatible free slot is available.
 * // OOP: Custom Checked Exception (extends Exception)
 */
public class ParkingFullException extends Exception {

    public ParkingFullException(String message) {
        super(message);
    }

    public ParkingFullException(String message, Throwable cause) {
        super(message, cause);
    }
}
