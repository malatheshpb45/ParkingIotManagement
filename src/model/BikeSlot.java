package model;

import enums.SlotStatus;
import enums.SlotType;
import enums.VehicleType;

/**
 * Slot tailored for bikes and two-wheelers.
 * // OOP: Inheritance + Polymorphism
 */
public class BikeSlot extends ParkingSlot {

    public BikeSlot(int floorNumber, int slotNumber) {
        super(floorNumber, slotNumber, SlotStatus.FREE);
    }

    public BikeSlot(int floorNumber, int slotNumber, SlotStatus status) {
        super(floorNumber, slotNumber, status);
    }

    @Override
    public boolean canFit(Vehicle vehicle) {
        return vehicle != null && vehicle.getVehicleType() == VehicleType.BIKE;
    }

    @Override
    public SlotType getSlotType() {
        return SlotType.BIKE;
    }
}
