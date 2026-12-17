package service;

import enums.VehicleType;
import interfaces.Payable;
import interfaces.PricingStrategy;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import model.Vehicle;
import repository.CsvFileRepository;

/**
 * Manages configurable hourly rates, minimum charges, and pricing strategies.
 * // OOP: Strategy Pattern + Collections (EnumMap) + File Persistence
 */
public class PricingService {

    private final Map<VehicleType, Double> hourlyRates = new EnumMap<>(VehicleType.class);
    private final Map<VehicleType, Double> minimumCharges = new EnumMap<>(VehicleType.class);
    private PricingStrategy activeStrategy;
    private final CsvFileRepository<PricingConfigRow, VehicleType> repository;

    public PricingService(Path dataDir) {
        this.activeStrategy = new StandardHourlyStrategy();
        this.repository = new CsvFileRepository<>(
            dataDir.resolve("pricing.csv"),
            "vehicleType,hourlyRate,minimumCharge",
            row -> row.type.name() + "," + row.hourlyRate + "," + row.minimumCharge,
            line -> {
                List<String> parts = CsvFileRepository.parseCsvLine(line);
                return new PricingConfigRow(
                    VehicleType.valueOf(parts.get(0).trim()),
                    Double.parseDouble(parts.get(1).trim()),
                    Double.parseDouble(parts.get(2).trim())
                );
            },
            row -> row.type
        );
        loadOrInitializeDefaults();
    }

    private void loadOrInitializeDefaults() {
        for (VehicleType type : VehicleType.values()) {
            hourlyRates.put(type, type.getDefaultHourlyRate());
            minimumCharges.put(type, type.getDefaultMinimumCharge());
        }
        try {
            if (repository.exists()) {
                for (PricingConfigRow row : repository.loadAll()) {
                    hourlyRates.put(row.type, row.hourlyRate);
                    minimumCharges.put(row.type, row.minimumCharge);
                }
            } else {
                persist();
            }
        } catch (IOException ex) {
            System.err.println("Warning: Failed to load pricing.csv, using defaults: " + ex.getMessage());
        }
    }

    public synchronized void updateRate(VehicleType type, double hourlyRate, double minimumCharge) {
        if (type == null) {
            throw new IllegalArgumentException("Vehicle type is required.");
        }
        if (hourlyRate <= 0 || minimumCharge < 0) {
            throw new IllegalArgumentException("Hourly rate must be > 0 and minimum charge must be >= 0.");
        }
        hourlyRates.put(type, Payable.roundCurrency(hourlyRate));
        minimumCharges.put(type, Payable.roundCurrency(minimumCharge));
        persist();
    }

    public synchronized void setStrategy(String strategyCode) {
        if ("PEAK".equalsIgnoreCase(strategyCode)) {
            this.activeStrategy = new PeakHourStrategy();
        } else {
            this.activeStrategy = new StandardHourlyStrategy();
        }
    }

    public synchronized PricingStrategy getActiveStrategy() {
        return activeStrategy;
    }

    public synchronized double getHourlyRate(VehicleType type) {
        return hourlyRates.getOrDefault(type, type.getDefaultHourlyRate());
    }

    public synchronized double getMinimumCharge(VehicleType type) {
        return minimumCharges.getOrDefault(type, type.getDefaultMinimumCharge());
    }

    public synchronized Map<VehicleType, Double> getAllHourlyRates() {
        return Collections.unmodifiableMap(new EnumMap<>(hourlyRates));
    }

    public synchronized Map<VehicleType, Double> getAllMinimumCharges() {
        return Collections.unmodifiableMap(new EnumMap<>(minimumCharges));
    }

    /**
     * Computes parking fee combining polymorphic Vehicle calculation and active PricingStrategy.
     */
    public synchronized double calculateFee(Vehicle vehicle, long durationMinutes) {
        VehicleType type = vehicle.getVehicleType();
        double rate = getHourlyRate(type);
        double minCharge = getMinimumCharge(type);
        double vehicleComputed = vehicle.calculateFee(durationMinutes, rate, minCharge);
        double strategyComputed = activeStrategy.computeFee(type, durationMinutes, rate, minCharge);
        if (activeStrategy instanceof PeakHourStrategy) {
            return strategyComputed;
        }
        return vehicleComputed;
    }

    private void persist() {
        List<PricingConfigRow> rows = new ArrayList<>();
        for (VehicleType type : VehicleType.values()) {
            rows.add(new PricingConfigRow(type, getHourlyRate(type), getMinimumCharge(type)));
        }
        try {
            repository.saveAll(rows);
        } catch (IOException ex) {
            System.err.println("Warning: Unable to save pricing.csv: " + ex.getMessage());
        }
    }

    private static class PricingConfigRow {
        final VehicleType type;
        final double hourlyRate;
        final double minimumCharge;

        PricingConfigRow(VehicleType type, double hourlyRate, double minimumCharge) {
            this.type = type;
            this.hourlyRate = hourlyRate;
            this.minimumCharge = minimumCharge;
        }
    }

    /**
     * Standard hourly billing strategy.
     * // OOP: Concrete Strategy implementation
     */
    public static class StandardHourlyStrategy implements PricingStrategy {
        @Override
        public double computeFee(VehicleType vehicleType, long durationMinutes, double hourlyRate, double minimumCharge) {
            long hours = PricingStrategy.billableHours(durationMinutes);
            return Payable.roundCurrency(enforceMinimum(hours * hourlyRate, minimumCharge));
        }

        @Override
        public String getStrategyName() {
            return "Standard Hourly";
        }
    }

    /**
     * Peak-hour surge pricing strategy (1.25x hourly multiplier).
     * // OOP: Concrete Strategy implementation
     */
    public static class PeakHourStrategy implements PricingStrategy {
        private static final double SURGE_MULTIPLIER = 1.25;

        @Override
        public double computeFee(VehicleType vehicleType, long durationMinutes, double hourlyRate, double minimumCharge) {
            long hours = PricingStrategy.billableHours(durationMinutes);
            return Payable.roundCurrency(enforceMinimum(hours * hourlyRate * SURGE_MULTIPLIER, minimumCharge));
        }

        @Override
        public String getStrategyName() {
            return "Peak Surge (1.25x)";
        }
    }
}
