package model;

import enums.VehicleType;
import interfaces.Payable;
import interfaces.PricingStrategy;

/**
 * Concrete vehicle class representing a heavy truck or bus.
 * // OOP: Inheritance (extends Vehicle) + Polymorphism (overrides calculateFee with heavy-vehicle logic)
 */
public class Truck extends Vehicle {

    // OOP: Static final constant for heavy vehicle extra handling fee per stay
    private static final double HEAVY_VEHICLE_MAINTENANCE_SURCHARGE = 2.00;

    public Truck(String vehicleNumber, String ownerName) {
        super(vehicleNumber, ownerName);
    }

    @Override
    public VehicleType getVehicleType() {
        return VehicleType.TRUCK;
    }

    @Override
    public double calculateFee(long durationMinutes, double hourlyRate, double minimumCharge) {
        long hours = PricingStrategy.billableHours(durationMinutes);
        double base = Math.max(hours * hourlyRate, minimumCharge);
        return Payable.roundCurrency(base + HEAVY_VEHICLE_MAINTENANCE_SURCHARGE);
    }
}
