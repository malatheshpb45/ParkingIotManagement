package model;

import enums.VehicleType;
import interfaces.Payable;
import interfaces.PricingStrategy;
import java.time.LocalDateTime;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Represents a completed parking payment record.
 * // OOP: Interface implementation (Payable), Encapsulation, Static counter
 */
public class Payment implements Payable {

    private static final AtomicInteger PAYMENT_COUNTER = new AtomicInteger(5000);

    private final String paymentId;
    private final String ticketId;
    private final String vehicleNumber;
    private final VehicleType vehicleType;
    private final double amount;
    private final long durationMinutes;
    private final LocalDateTime paidAt;
    private final String strategyName;

    public Payment(Ticket ticket, double amount, long durationMinutes, LocalDateTime paidAt, String strategyName) {
        this(
            "PAY-" + PAYMENT_COUNTER.incrementAndGet(),
            ticket.getTicketId(),
            ticket.getVehicle().getVehicleNumber(),
            ticket.getVehicle().getVehicleType(),
            amount,
            durationMinutes,
            paidAt,
            strategyName
        );
    }

    public Payment(
        String paymentId,
        String ticketId,
        String vehicleNumber,
        VehicleType vehicleType,
        double amount,
        long durationMinutes,
        LocalDateTime paidAt,
        String strategyName
    ) {
        if (paymentId == null || paymentId.isBlank()) {
            throw new IllegalArgumentException("Payment ID cannot be empty.");
        }
        if (amount < 0) {
            throw new IllegalArgumentException("Payment amount cannot be negative.");
        }
        this.paymentId = paymentId.trim().toUpperCase();
        this.ticketId = ticketId;
        this.vehicleNumber = vehicleNumber;
        this.vehicleType = vehicleType;
        this.amount = Payable.roundCurrency(amount);
        this.durationMinutes = Math.max(1L, durationMinutes);
        this.paidAt = paidAt == null ? LocalDateTime.now() : paidAt;
        this.strategyName = strategyName == null ? "Standard Hourly" : strategyName;
        syncCounterFromId(this.paymentId);
    }

    public static void syncCounterFromId(String paymentId) {
        if (paymentId != null && paymentId.startsWith("PAY-")) {
            try {
                int numeric = Integer.parseInt(paymentId.substring(4));
                PAYMENT_COUNTER.updateAndGet(current -> Math.max(current, numeric));
            } catch (NumberFormatException ignored) {
                // Ignore custom IDs
            }
        }
    }

    @Override
    public double calculateFee(long durationMinutes, double hourlyRate, double minimumCharge) {
        long hours = PricingStrategy.billableHours(durationMinutes);
        return Payable.roundCurrency(Math.max(hours * hourlyRate, minimumCharge));
    }

    @Override
    public double getMinimumCharge() {
        return vehicleType.getDefaultMinimumCharge();
    }

    public String getPaymentId() {
        return paymentId;
    }

    public String getTicketId() {
        return ticketId;
    }

    public String getVehicleNumber() {
        return vehicleNumber;
    }

    public VehicleType getVehicleType() {
        return vehicleType;
    }

    public double getAmount() {
        return amount;
    }

    public long getDurationMinutes() {
        return durationMinutes;
    }

    public LocalDateTime getPaidAt() {
        return paidAt;
    }

    public String getStrategyName() {
        return strategyName;
    }
}
