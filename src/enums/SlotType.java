package enums;

/**
 * Enum representing physical parking slot categories.
 * // OOP: Enum with fields and helper methods
 */
public enum SlotType {
    BIKE("Bike Slot", 1),
    COMPACT("Compact Slot", 2),
    LARGE("Large Slot", 3),
    EV("EV Charging Slot", 4);

    private final String displayName;
    private final int sizeRank;

    SlotType(String displayName, int sizeRank) {
        this.displayName = displayName;
        this.sizeRank = sizeRank;
    }

    public String getDisplayName() {
        return displayName;
    }

    public int getSizeRank() {
        return sizeRank;
    }

    public static SlotType fromString(String value) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Slot type cannot be empty.");
        }
        String normalized = value.trim().toUpperCase().replace(" ", "_");
        return SlotType.valueOf(normalized);
    }
}
