package model;

import interfaces.Payable;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Represents a parking ticket linking a Vehicle and a ParkingSlot.
 * // OOP: Aggregation (Ticket has Vehicle and ParkingSlot), Static Counter, Inner Class (Receipt)
 */
public class Ticket implements Comparable<Ticket> {

    // OOP: Static final formatter constant & static atomic counter for unique ticket IDs
    public static final DateTimeFormatter DISPLAY_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final AtomicInteger TICKET_COUNTER = new AtomicInteger(1000);

    private final String ticketId;
    private final Vehicle vehicle;
    private final ParkingSlot slot;
    private final LocalDateTime entryTime;
    private LocalDateTime exitTime;
    private double feePaid;
    private boolean active;
    private Receipt receipt;

    /**
     * Creates a new active ticket with an auto-generated ID.
     */
    public Ticket(Vehicle vehicle, ParkingSlot slot, LocalDateTime entryTime) {
        this("TKT-" + TICKET_COUNTER.incrementAndGet(), vehicle, slot, entryTime, null, 0.0, true, null);
    }

    /**
     * Restores a ticket from persistent storage.
     */
    public Ticket(
        String ticketId,
        Vehicle vehicle,
        ParkingSlot slot,
        LocalDateTime entryTime,
        LocalDateTime exitTime,
        double feePaid,
        boolean active,
        String strategyName
    ) {
        if (ticketId == null || ticketId.isBlank()) {
            throw new IllegalArgumentException("Ticket ID cannot be empty.");
        }
        if (vehicle == null || slot == null) {
            throw new IllegalArgumentException("Ticket requires both a valid Vehicle and ParkingSlot.");
        }
        this.ticketId = ticketId.trim().toUpperCase();
        this.vehicle = vehicle;
        this.slot = slot;
        this.entryTime = entryTime == null ? LocalDateTime.now() : entryTime;
        this.exitTime = exitTime;
        this.feePaid = feePaid;
        this.active = active;
        syncCounterFromId(this.ticketId);
        if (!active && exitTime != null) {
            this.receipt = new Receipt(
                "RCP-" + this.ticketId.replace("TKT-", ""),
                computeDurationMinutes(this.entryTime, exitTime),
                feePaid,
                exitTime,
                strategyName == null ? "Standard Hourly" : strategyName
            );
        }
    }

    public static void syncCounterFromId(String ticketId) {
        if (ticketId != null && ticketId.startsWith("TKT-")) {
            try {
                int numeric = Integer.parseInt(ticketId.substring(4));
                TICKET_COUNTER.updateAndGet(current -> Math.max(current, numeric));
            } catch (NumberFormatException ignored) {
                // Non-numeric custom IDs do not affect counter sequence
            }
        }
    }

    public static long computeDurationMinutes(LocalDateTime start, LocalDateTime end) {
        long minutes = Duration.between(start, end).toMinutes();
        return Math.max(1L, minutes);
    }

    public Receipt closeTicket(LocalDateTime exitTime, double feePaid, String strategyName) {
        if (!active) {
            throw new IllegalStateException("Ticket " + ticketId + " is already closed.");
        }
        this.exitTime = exitTime == null ? LocalDateTime.now() : exitTime;
        this.feePaid = Payable.roundCurrency(feePaid);
        this.active = false;
        long durationMinutes = computeDurationMinutes(this.entryTime, this.exitTime);
        String receiptId = "RCP-" + this.ticketId.replace("TKT-", "");
        this.receipt = new Receipt(receiptId, durationMinutes, this.feePaid, this.exitTime, strategyName);
        return this.receipt;
    }

    public String getTicketId() {
        return ticketId;
    }

    public Vehicle getVehicle() {
        return vehicle;
    }

    public ParkingSlot getSlot() {
        return slot;
    }

    public LocalDateTime getEntryTime() {
        return entryTime;
    }

    public LocalDateTime getExitTime() {
        return exitTime;
    }

    public double getFeePaid() {
        return feePaid;
    }

    public boolean isActive() {
        return active;
    }

    public Receipt getReceipt() {
        return receipt;
    }

    @Override
    public int compareTo(Ticket other) {
        return other.entryTime.compareTo(this.entryTime);
    }

    /**
     * Non-static inner class representing the exit receipt tied to its enclosing Ticket.
     * // OOP: Inner Class accessing enclosing Ticket fields directly
     */
    public class Receipt {

        private final String receiptId;
        private final long durationMinutes;
        private final double amountPaid;
        private final LocalDateTime issuedAt;
        private final String strategyUsed;

        public Receipt(
            String receiptId,
            long durationMinutes,
            double amountPaid,
            LocalDateTime issuedAt,
            String strategyUsed
        ) {
            this.receiptId = receiptId;
            this.durationMinutes = durationMinutes;
            this.amountPaid = amountPaid;
            this.issuedAt = issuedAt;
            this.strategyUsed = strategyUsed == null ? "Standard Hourly" : strategyUsed;
        }

        public String getReceiptId() {
            return receiptId;
        }

        public String getTicketId() {
            return Ticket.this.ticketId;
        }

        public String getVehicleNumber() {
            return Ticket.this.vehicle.getVehicleNumber();
        }

        public String getOwnerName() {
            return Ticket.this.vehicle.getOwnerName();
        }

        public String getSlotId() {
            return Ticket.this.slot.getSlotId();
        }

        public long getDurationMinutes() {
            return durationMinutes;
        }

        public double getAmountPaid() {
            return amountPaid;
        }

        public LocalDateTime getIssuedAt() {
            return issuedAt;
        }

        public String getStrategyUsed() {
            return strategyUsed;
        }

        public String formatPrintableReceipt() {
            return String.join("\n",
                "=== PARKING PAYMENT RECEIPT ===",
                "Receipt ID   : " + receiptId,
                "Ticket ID    : " + Ticket.this.ticketId,
                "Vehicle No   : " + Ticket.this.vehicle.getVehicleNumber(),
                "Vehicle Type : " + Ticket.this.vehicle.getVehicleType().getDisplayName(),
                "Owner        : " + Ticket.this.vehicle.getOwnerName(),
                "Slot         : " + Ticket.this.slot.getSlotId(),
                "Entry Time   : " + Ticket.this.entryTime.format(DISPLAY_FORMAT),
                "Exit Time    : " + issuedAt.format(DISPLAY_FORMAT),
                "Duration     : " + durationMinutes + " min",
                "Pricing Rule : " + strategyUsed,
                "Total Paid   : " + Payable.formatCurrency(amountPaid),
                "==============================="
            );
        }
    }
}
