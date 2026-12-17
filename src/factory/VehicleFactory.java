package factory;

import enums.VehicleType;
import exception.InvalidVehicleException;
import model.Bike;
import model.Car;
import model.ElectricCar;
import model.Truck;
import model.Vehicle;

/**
 * Factory class encapsulating concrete Vehicle instantiation.
 * // OOP: Factory Design Pattern
 */
public final class VehicleFactory {

    private VehicleFactory() {
        // Prevent instantiation of utility factory
    }

    public static Vehicle createVehicle(VehicleType type, String vehicleNumber, String ownerName) {
        if (type == null) {
            throw new InvalidVehicleException("Vehicle type is required.");
        }
        return switch (type) {
            case BIKE -> new Bike(vehicleNumber, ownerName);
            case CAR -> new Car(vehicleNumber, ownerName);
            case TRUCK -> new Truck(vehicleNumber, ownerName);
            case ELECTRIC_CAR -> new ElectricCar(vehicleNumber, ownerName);
        };
    }

    public static Vehicle createVehicle(String typeStr, String vehicleNumber, String ownerName) {
        try {
            VehicleType type = VehicleType.fromString(typeStr);
            return createVehicle(type, vehicleNumber, ownerName);
        } catch (IllegalArgumentException ex) {
            throw new InvalidVehicleException("Unsupported vehicle type: " + typeStr);
        }
    }
}
