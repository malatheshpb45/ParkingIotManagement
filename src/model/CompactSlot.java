package model;

import enums.SlotStatus;
import enums.SlotType;
import enums.VehicleType;

/**
 * Standard compact slot for passenger cars (and fallback for bikes or EVs).
 * // OOP: Inheritance + Polymorphism
 */
public class CompactSlot extends ParkingSlot {

    public CompactSlot(int floorNumber, int slotNumber) {
        super(floorNumber, slotNumber, SlotStatus.FREE);
    }

    public CompactSlot(int floorNumber, int slotNumber, SlotStatus status) {
        super(floorNumber, slotNumber, status);
    }

    @Override
    public boolean canFit(Vehicle vehicle) {
        if (vehicle == null) {
            return false;
        }
        VehicleType type = vehicle.getVehicleType();
        return type == VehicleType.CAR || type == VehicleType.ELECTRIC_CAR || type == VehicleType.BIKE;
    }

    @Override
    public SlotType getSlotType() {
        return SlotType.COMPACT;
    }
}
