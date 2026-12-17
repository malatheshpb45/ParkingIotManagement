package model;

import enums.VehicleType;
import interfaces.Payable;
import interfaces.PricingStrategy;

/**
 * Concrete vehicle class representing an Electric Vehicle (EV).
 * // OOP: Inheritance (extends Vehicle) + Polymorphism (overrides calculateFee with eco discount)
 */
public class ElectricCar extends Vehicle {

    // OOP: Static final eco-discount multiplier (10% discount on computed hourly fee)
    private static final double ECO_DISCOUNT_MULTIPLIER = 0.90;

    public ElectricCar(String vehicleNumber, String ownerName) {
        super(vehicleNumber, ownerName);
    }

    @Override
    public VehicleType getVehicleType() {
        return VehicleType.ELECTRIC_CAR;
    }

    @Override
    public double calculateFee(long durationMinutes, double hourlyRate, double minimumCharge) {
        long hours = PricingStrategy.billableHours(durationMinutes);
        double discounted = (hours * hourlyRate) * ECO_DISCOUNT_MULTIPLIER;
        return Payable.roundCurrency(Math.max(discounted, minimumCharge));
    }
}
