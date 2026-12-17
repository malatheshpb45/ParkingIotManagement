package interfaces;

/**
 * Interface for entities capable of computing and formatting payable fees.
 * // OOP: Interface with abstract, default, and static methods
 */
public interface Payable {

    double calculateFee(long durationMinutes, double hourlyRate, double minimumCharge);

    double getMinimumCharge();

    // OOP: Default method in interface
    default boolean isZeroAmount(double amount) {
        return amount <= 0.0;
    }

    // OOP: Static utility method in interface
    static double roundCurrency(double amount) {
        return Math.round(amount * 100.0) / 100.0;
    }

    // OOP: Static formatting helper in interface
    static String formatCurrency(double amount) {
        return String.format("$%.2f", roundCurrency(amount));
    }
}
