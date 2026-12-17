package model;

import enums.SlotStatus;
import enums.SlotType;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Represents a single parking floor composed of ParkingSlot objects.
 * // OOP: Composition (Floor has ParkingSlots) + Encapsulation + Collections
 */
public class Floor implements Comparable<Floor> {

    private int floorNumber;
    private String floorName;
    private final List<ParkingSlot> slots;

    public Floor(int floorNumber, String floorName) {
        setFloorNumber(floorNumber);
        setFloorName(floorName);
        this.slots = new ArrayList<>();
    }

    public int getFloorNumber() {
        return floorNumber;
    }

    public final void setFloorNumber(int floorNumber) {
        if (floorNumber <= 0) {
            throw new IllegalArgumentException("Floor number must be positive.");
        }
        this.floorNumber = floorNumber;
    }

    public String getFloorName() {
        return floorName;
    }

    public final void setFloorName(String floorName) {
        if (floorName == null || floorName.isBlank()) {
            this.floorName = "Floor " + floorNumber;
        } else {
            this.floorName = floorName.trim();
        }
    }

    public void addSlot(ParkingSlot slot) {
        if (slot == null) {
            throw new IllegalArgumentException("Slot cannot be null.");
        }
        boolean exists = slots.stream().anyMatch(s -> s.getSlotId().equals(slot.getSlotId()));
        if (exists) {
            throw new IllegalArgumentException("Slot " + slot.getSlotId() + " already exists on floor " + floorNumber);
        }
        slots.add(slot);
        Collections.sort(slots);
    }

    public boolean removeSlot(String slotId) {
        Optional<ParkingSlot> target = findSlot(slotId);
        if (target.isEmpty()) {
            return false;
        }
        if (target.get().getStatus() == SlotStatus.OCCUPIED) {
            throw new IllegalStateException("Cannot remove an occupied slot (" + slotId + "). Unpark the vehicle first.");
        }
        return slots.remove(target.get());
    }

    public Optional<ParkingSlot> findSlot(String slotId) {
        if (slotId == null) {
            return Optional.empty();
        }
        return slots.stream().filter(s -> s.getSlotId().equalsIgnoreCase(slotId.trim())).findFirst();
    }

    public List<ParkingSlot> getSlots() {
        return Collections.unmodifiableList(slots);
    }

    public int getNextSlotNumber() {
        return slots.stream().mapToInt(ParkingSlot::getSlotNumber).max().orElse(0) + 1;
    }

    public long countByStatus(SlotStatus status) {
        return slots.stream().filter(s -> s.getStatus() == status).count();
    }

    public Map<SlotType, Long> countOccupiedByType() {
        Map<SlotType, Long> counts = new EnumMap<>(SlotType.class);
        for (SlotType type : SlotType.values()) {
            counts.put(type, 0L);
        }
        for (ParkingSlot slot : slots) {
            if (slot.getStatus() == SlotStatus.OCCUPIED) {
                counts.put(slot.getSlotType(), counts.get(slot.getSlotType()) + 1);
            }
        }
        return counts;
    }

    @Override
    public int compareTo(Floor other) {
        return Integer.compare(this.floorNumber, other.floorNumber);
    }
}
