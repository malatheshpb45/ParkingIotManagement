package model;

import enums.SlotStatus;
import enums.SlotType;

/**
 * Abstract base class representing a physical parking slot on a floor.
 * // OOP: Abstraction + Encapsulation + Comparable for nearest-slot ordering
 */
public abstract class ParkingSlot implements Comparable<ParkingSlot> {

    private final String slotId;
    private int floorNumber;
    private int slotNumber;
    private SlotStatus status;
    private String occupiedByVehicleNumber;

    protected ParkingSlot(int floorNumber, int slotNumber, SlotStatus status) {
        if (floorNumber <= 0) {
            throw new IllegalArgumentException("Floor number must be positive.");
        }
        if (slotNumber <= 0) {
            throw new IllegalArgumentException("Slot number must be positive.");
        }
        this.floorNumber = floorNumber;
        this.slotNumber = slotNumber;
        this.slotId = formatSlotId(floorNumber, slotNumber);
        this.status = status == null ? SlotStatus.FREE : status;
        this.occupiedByVehicleNumber = "";
    }

    public static String formatSlotId(int floorNumber, int slotNumber) {
        return String.format("F%d-S%02d", floorNumber, slotNumber);
    }

    public String getSlotId() {
        return slotId;
    }

    public int getFloorNumber() {
        return floorNumber;
    }

    public void setFloorNumber(int floorNumber) {
        if (floorNumber <= 0) {
            throw new IllegalArgumentException("Floor number must be positive.");
        }
        this.floorNumber = floorNumber;
    }

    public int getSlotNumber() {
        return slotNumber;
    }

    public void setSlotNumber(int slotNumber) {
        if (slotNumber <= 0) {
            throw new IllegalArgumentException("Slot number must be positive.");
        }
        this.slotNumber = slotNumber;
    }

    public SlotStatus getStatus() {
        return status;
    }

    public void setStatus(SlotStatus status) {
        if (status == null) {
            throw new IllegalArgumentException("Slot status cannot be null.");
        }
        this.status = status;
        if (status != SlotStatus.OCCUPIED) {
            this.occupiedByVehicleNumber = "";
        }
    }

    public String getOccupiedByVehicleNumber() {
        return occupiedByVehicleNumber;
    }

    public void assignVehicle(String vehicleNumber) {
        this.status = SlotStatus.OCCUPIED;
        this.occupiedByVehicleNumber = vehicleNumber == null ? "" : vehicleNumber;
    }

    public void releaseSlot() {
        this.status = SlotStatus.FREE;
        this.occupiedByVehicleNumber = "";
    }

    public boolean isAvailableFor(Vehicle vehicle) {
        return status.isAllocatable() && canFit(vehicle);
    }

    // OOP: Abstract methods overridden polymorphically by slot subclasses
    public abstract boolean canFit(Vehicle vehicle);

    public abstract SlotType getSlotType();

    @Override
    public int compareTo(ParkingSlot other) {
        int floorCompare = Integer.compare(this.floorNumber, other.floorNumber);
        if (floorCompare != 0) {
            return floorCompare;
        }
        return Integer.compare(this.slotNumber, other.slotNumber);
    }

    @Override
    public String toString() {
        return slotId + " (" + getSlotType().getDisplayName() + ", " + status.getDisplayName() + ")";
    }
}
