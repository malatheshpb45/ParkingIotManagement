package factory;

import enums.SlotStatus;
import enums.SlotType;
import model.BikeSlot;
import model.CompactSlot;
import model.EVSlot;
import model.LargeSlot;
import model.ParkingSlot;

/**
 * Factory class encapsulating concrete ParkingSlot instantiation.
 * // OOP: Factory Design Pattern
 */
public final class SlotFactory {

    private SlotFactory() {
        // Prevent instantiation of utility factory
    }

    public static ParkingSlot createSlot(SlotType type, int floorNumber, int slotNumber) {
        return createSlot(type, floorNumber, slotNumber, SlotStatus.FREE);
    }

    public static ParkingSlot createSlot(SlotType type, int floorNumber, int slotNumber, SlotStatus status) {
        if (type == null) {
            throw new IllegalArgumentException("Slot type is required.");
        }
        return switch (type) {
            case BIKE -> new BikeSlot(floorNumber, slotNumber, status);
            case COMPACT -> new CompactSlot(floorNumber, slotNumber, status);
            case LARGE -> new LargeSlot(floorNumber, slotNumber, status);
            case EV -> new EVSlot(floorNumber, slotNumber, status);
        };
    }
}
