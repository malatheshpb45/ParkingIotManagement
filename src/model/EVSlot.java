package model;

import enums.SlotStatus;
import enums.SlotType;
import enums.VehicleType;

/**
 * Dedicated slot equipped for Electric Vehicles.
 * // OOP: Inheritance + Polymorphism
 */
public class EVSlot extends ParkingSlot {

    public EVSlot(int floorNumber, int slotNumber) {
        super(floorNumber, slotNumber, SlotStatus.FREE);
    }

    public EVSlot(int floorNumber, int slotNumber, SlotStatus status) {
        super(floorNumber, slotNumber, status);
    }

    @Override
    public boolean canFit(Vehicle vehicle) {
        return vehicle != null && vehicle.getVehicleType() == VehicleType.ELECTRIC_CAR;
    }

    @Override
    public SlotType getSlotType() {
        return SlotType.EV;
    }
}
