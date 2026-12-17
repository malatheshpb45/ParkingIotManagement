package model;

import enums.VehicleType;
import exception.InvalidVehicleException;
import interfaces.Payable;
import interfaces.PricingStrategy;

/**
 * Abstract base class for all vehicles entering the parking lot.
 * // OOP: Abstraction (abstract class) + Encapsulation (private fields with validation)
 */
public abstract class Vehicle implements Payable {

    private String vehicleNumber;
    private String ownerName;

    protected Vehicle(String vehicleNumber, String ownerName) {
        setVehicleNumber(vehicleNumber);
        setOwnerName(ownerName);
    }

    public String getVehicleNumber() {
        return vehicleNumber;
    }

    public final void setVehicleNumber(String vehicleNumber) {
        if (vehicleNumber == null || vehicleNumber.isBlank()) {
            throw new InvalidVehicleException("Vehicle number cannot be empty.");
        }
        String normalized = vehicleNumber.trim().toUpperCase().replaceAll("\\s+", "-");
        if (normalized.length() < 3 || normalized.length() > 20 || !normalized.matches("[A-Z0-9-]+")) {
            throw new InvalidVehicleException(
                "Vehicle number must be 3-20 characters containing only letters, numbers, or hyphens."
            );
        }
        this.vehicleNumber = normalized;
    }

    public String getOwnerName() {
        return ownerName;
    }

    public final void setOwnerName(String ownerName) {
        if (ownerName == null || ownerName.isBlank()) {
            throw new InvalidVehicleException("Owner name cannot be empty.");
        }
        String trimmed = ownerName.trim();
        if (trimmed.length() < 2 || trimmed.length() > 60) {
            throw new InvalidVehicleException("Owner name must be between 2 and 60 characters.");
        }
        this.ownerName = trimmed;
    }

    // OOP: Abstract methods overridden polymorphically by concrete vehicle subclasses
    public abstract VehicleType getVehicleType();

    @Override
    public double getMinimumCharge() {
        return getVehicleType().getDefaultMinimumCharge();
    }

    @Override
    public double calculateFee(long durationMinutes, double hourlyRate, double minimumCharge) {
        long hours = PricingStrategy.billableHours(durationMinutes);
        return Payable.roundCurrency(Math.max(hours * hourlyRate, minimumCharge));
    }

    @Override
    public String toString() {
        return getVehicleType().getDisplayName() + " [" + vehicleNumber + ", Owner: " + ownerName + "]";
    }
}
