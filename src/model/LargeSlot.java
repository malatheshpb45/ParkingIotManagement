package model;

import enums.SlotStatus;
import enums.SlotType;
import enums.VehicleType;

/**
 * Large slot designed for trucks/buses (and fallback for cars/EVs).
 * // OOP: Inheritance + Polymorphism
 */
public class LargeSlot extends ParkingSlot {

    public LargeSlot(int floorNumber, int slotNumber) {
        super(floorNumber, slotNumber, SlotStatus.FREE);
    }

    public LargeSlot(int floorNumber, int slotNumber, SlotStatus status) {
        super(floorNumber, slotNumber, status);
    }

    @Override
    public boolean canFit(Vehicle vehicle) {
        if (vehicle == null) {
            return false;
        }
        VehicleType type = vehicle.getVehicleType();
        return type == VehicleType.TRUCK || type == VehicleType.CAR || type == VehicleType.ELECTRIC_CAR;
    }

    @Override
    public SlotType getSlotType() {
        return SlotType.LARGE;
    }
}
