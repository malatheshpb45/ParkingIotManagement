package model;

import enums.VehicleType;

/**
 * Concrete vehicle class representing a motorcycle or scooter.
 * // OOP: Inheritance (extends Vehicle) + Polymorphism (method overriding)
 */
public class Bike extends Vehicle {

    public Bike(String vehicleNumber, String ownerName) {
        super(vehicleNumber, ownerName);
    }

    @Override
    public VehicleType getVehicleType() {
        return VehicleType.BIKE;
    }
}
