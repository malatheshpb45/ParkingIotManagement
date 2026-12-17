package exception;

/**
 * Checked exception thrown when attempting to park a vehicle that is already parked.
 * // OOP: Custom Checked Exception (extends Exception)
 */
public class DuplicateVehicleException extends Exception {

    public DuplicateVehicleException(String message) {
        super(message);
    }
}
