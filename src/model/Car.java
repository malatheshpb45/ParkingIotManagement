package model;

import enums.VehicleType;

/**
 * Concrete vehicle class representing a standard passenger car.
 * // OOP: Inheritance (extends Vehicle) + Polymorphism (method overriding)
 */
public class Car extends Vehicle {

    public Car(String vehicleNumber, String ownerName) {
        super(vehicleNumber, ownerName);
    }

    @Override
    public VehicleType getVehicleType() {
        return VehicleType.CAR;
    }
}
