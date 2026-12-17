package enums;

/**
 * Enum representing supported vehicle categories along with default pricing metadata.
 * // OOP: Enum with fields, constructor, and methods
 */
public enum VehicleType {
    BIKE("Bike", 2.00, 2.00),
    CAR("Car", 5.00, 5.00),
    TRUCK("Truck / Bus", 10.00, 10.00),
    ELECTRIC_CAR("Electric Vehicle (EV)", 4.00, 4.00);

    private final String displayName;
    private final double defaultHourlyRate;
    private final double defaultMinimumCharge;

    VehicleType(String displayName, double defaultHourlyRate, double defaultMinimumCharge) {
        this.displayName = displayName;
        this.defaultHourlyRate = defaultHourlyRate;
        this.defaultMinimumCharge = defaultMinimumCharge;
    }

    public String getDisplayName() {
        return displayName;
    }

    public double getDefaultHourlyRate() {
        return defaultHourlyRate;
    }

    public double getDefaultMinimumCharge() {
        return defaultMinimumCharge;
    }

    /**
     * Parses a user-supplied vehicle type string case-insensitively.
     */
    public static VehicleType fromString(String value) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Vehicle type cannot be empty.");
        }
        String normalized = value.trim().toUpperCase().replace(" ", "_").replace("-", "_");
        if ("EV".equals(normalized) || "ELECTRIC".equals(normalized)) {
            return ELECTRIC_CAR;
        }
        if ("BUS".equals(normalized) || "TRUCK/BUS".equals(normalized) || "TRUCK_BUS".equals(normalized)) {
            return TRUCK;
        }
        return VehicleType.valueOf(normalized);
    }
}
