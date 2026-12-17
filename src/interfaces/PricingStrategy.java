package interfaces;

import enums.VehicleType;

/**
 * Strategy interface for calculating parking fees.
 * // OOP: Strategy Pattern Interface with default and static methods
 */
public interface PricingStrategy {

    double computeFee(VehicleType vehicleType, long durationMinutes, double hourlyRate, double minimumCharge);

    String getStrategyName();

    // OOP: Default method enforcing minimum charge floor
    default double enforceMinimum(double rawFee, double minimumCharge) {
        return Math.max(rawFee, minimumCharge);
    }

    // OOP: Static helper computing billable hours (rounded up, minimum 1 hour)
    static long billableHours(long durationMinutes) {
        if (durationMinutes <= 0) {
            return 1;
        }
        return (long) Math.ceil(durationMinutes / 60.0);
    }
}
