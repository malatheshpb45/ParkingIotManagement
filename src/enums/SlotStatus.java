package enums;

/**
 * Enum representing the lifecycle status of a parking slot.
 * // OOP: Enum with fields and behavior
 */
public enum SlotStatus {
    FREE("Free", "free", true),
    OCCUPIED("Occupied", "occupied", false),
    RESERVED("Reserved", "reserved", false),
    MAINTENANCE("Under Maintenance", "maintenance", false);

    private final String displayName;
    private final String cssClass;
    private final boolean allocatable;

    SlotStatus(String displayName, String cssClass, boolean allocatable) {
        this.displayName = displayName;
        this.cssClass = cssClass;
        this.allocatable = allocatable;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getCssClass() {
        return cssClass;
    }

    public boolean isAllocatable() {
        return allocatable;
    }

    public static SlotStatus fromString(String value) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Slot status cannot be empty.");
        }
        return SlotStatus.valueOf(value.trim().toUpperCase());
    }
}
