package exception;

/**
 * Checked exception thrown when a ticket ID or parked vehicle cannot be found.
 * // OOP: Custom Checked Exception (extends Exception)
 */
public class TicketNotFoundException extends Exception {

    public TicketNotFoundException(String message) {
        super(message);
    }
}
