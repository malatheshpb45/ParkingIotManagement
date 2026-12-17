package service;

import enums.VehicleType;
import factory.VehicleFactory;
import interfaces.Payable;
import interfaces.Searchable;
import java.io.IOException;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import model.ParkingSlot;
import model.Payment;
import model.Ticket;
import model.Vehicle;
import repository.CsvFileRepository;

/**
 * Manages active and completed parking tickets, payments, search, and history filtering.
 * // OOP: Searchable interface, Method Overloading, Generics, Lambdas, and Anonymous Inner Class
 */
public class TicketService implements Searchable<Ticket> {

    private final Map<String, Ticket> activeTicketsById = new LinkedHashMap<>();
    private final List<Ticket> completedTickets = new ArrayList<>();
    private final List<Payment> payments = new ArrayList<>();

    private final Path ticketsCsvPath;
    private final CsvFileRepository<Payment, String> paymentRepository;

    public TicketService(Path dataDir) {
        this.ticketsCsvPath = dataDir.resolve("tickets.csv");
        this.paymentRepository = new CsvFileRepository<>(
            dataDir.resolve("payments.csv"),
            "paymentId,ticketId,vehicleNumber,vehicleType,amount,durationMinutes,paidAt,strategyName",
            payment -> String.join(",",
                CsvFileRepository.escapeCsv(payment.getPaymentId()),
                CsvFileRepository.escapeCsv(payment.getTicketId()),
                CsvFileRepository.escapeCsv(payment.getVehicleNumber()),
                payment.getVehicleType().name(),
                String.valueOf(payment.getAmount()),
                String.valueOf(payment.getDurationMinutes()),
                payment.getPaidAt().toString(),
                CsvFileRepository.escapeCsv(payment.getStrategyName())
            ),
            line -> {
                List<String> p = CsvFileRepository.parseCsvLine(line);
                return new Payment(
                    p.get(0),
                    p.get(1),
                    p.get(2),
                    VehicleType.valueOf(p.get(3).trim()),
                    Double.parseDouble(p.get(4).trim()),
                    Long.parseLong(p.get(5).trim()),
                    LocalDateTime.parse(p.get(6).trim()),
                    p.size() > 7 ? p.get(7) : "Standard Hourly"
                );
            },
            Payment::getPaymentId
        );
    }

    public boolean hasPersistedTickets() {
        return java.nio.file.Files.exists(ticketsCsvPath);
    }

    public synchronized void loadFromDisk(Function<String, Optional<ParkingSlot>> slotResolver) {
        activeTicketsById.clear();
        completedTickets.clear();
        payments.clear();

        CsvFileRepository<TicketRow, String> ticketRepo = createTicketRepository(slotResolver);
        try {
            if (ticketRepo.exists()) {
                for (TicketRow row : ticketRepo.loadAll()) {
                    if (row.ticket.isActive()) {
                        activeTicketsById.put(row.ticket.getTicketId(), row.ticket);
                        row.ticket.getSlot().assignVehicle(row.ticket.getVehicle().getVehicleNumber());
                    } else {
                        completedTickets.add(row.ticket);
                    }
                }
            }
            if (paymentRepository.exists()) {
                payments.addAll(paymentRepository.loadAll());
            }
        } catch (IOException ex) {
            System.err.println("Warning: Failed to load ticket/payment history: " + ex.getMessage());
        }
    }

    public synchronized void addActiveTicket(Ticket ticket) {
        activeTicketsById.put(ticket.getTicketId(), ticket);
    }

    public synchronized void recordCheckout(Ticket ticket, Payment payment) {
        activeTicketsById.remove(ticket.getTicketId());
        completedTickets.add(ticket);
        payments.add(payment);
    }

    public synchronized boolean isVehicleParked(String vehicleNumber) {
        if (vehicleNumber == null) {
            return false;
        }
        String normalized = vehicleNumber.trim().toUpperCase().replaceAll("\\s+", "-");
        return activeTicketsById.values().stream()
            .anyMatch(t -> t.getVehicle().getVehicleNumber().equalsIgnoreCase(normalized));
    }

    // OOP: Method Overloading (findActiveTicket by exact ticket ID)
    public synchronized Optional<Ticket> findActiveTicket(String ticketId) {
        if (ticketId == null || ticketId.isBlank()) {
            return Optional.empty();
        }
        return Optional.ofNullable(activeTicketsById.get(ticketId.trim().toUpperCase()));
    }

    // OOP: Method Overloading (findActiveTicket by ticket ID OR vehicle number)
    public synchronized Optional<Ticket> findActiveTicket(String ticketOrVehicle, boolean matchByVehicleNumber) {
        Optional<Ticket> byId = findActiveTicket(ticketOrVehicle);
        if (byId.isPresent() || !matchByVehicleNumber || ticketOrVehicle == null) {
            return byId;
        }
        String normalized = ticketOrVehicle.trim().toUpperCase().replaceAll("\\s+", "-");
        return activeTicketsById.values().stream()
            .filter(t -> t.getVehicle().getVehicleNumber().equalsIgnoreCase(normalized))
            .findFirst();
    }

    public synchronized List<Ticket> getActiveTickets() {
        List<Ticket> list = new ArrayList<>(activeTicketsById.values());
        Collections.sort(list);
        return list;
    }

    public synchronized List<Ticket> getCompletedTickets() {
        List<Ticket> list = new ArrayList<>(completedTickets);
        sortByExitTimeDescending(list);
        return list;
    }

    /**
     * Filters completed tickets by optional date and optional vehicle type.
     */
    public synchronized List<Ticket> filterHistory(LocalDate dateFilter, VehicleType typeFilter) {
        // OOP: Lambda expressions in Java Stream filtering
        List<Ticket> filtered = completedTickets.stream()
            .filter(t -> dateFilter == null || (t.getExitTime() != null && t.getExitTime().toLocalDate().equals(dateFilter)))
            .filter(t -> typeFilter == null || t.getVehicle().getVehicleType() == typeFilter)
            .collect(Collectors.toList());
        sortByExitTimeDescending(filtered);
        return filtered;
    }

    private void sortByExitTimeDescending(List<Ticket> list) {
        // OOP: Anonymous Inner Class implementing Comparator<Ticket>
        Collections.sort(list, new Comparator<Ticket>() {
            @Override
            public int compare(Ticket a, Ticket b) {
                LocalDateTime exitA = a.getExitTime() != null ? a.getExitTime() : a.getEntryTime();
                LocalDateTime exitB = b.getExitTime() != null ? b.getExitTime() : b.getEntryTime();
                return exitB.compareTo(exitA);
            }
        });
    }

    public synchronized double getTodaysRevenue() {
        LocalDate today = LocalDate.now();
        double total = payments.stream()
            .filter(p -> p.getPaidAt().toLocalDate().equals(today))
            .mapToDouble(Payment::getAmount)
            .sum();
        return Payable.roundCurrency(total);
    }

    public synchronized double getTotalRevenue() {
        double total = payments.stream().mapToDouble(Payment::getAmount).sum();
        return Payable.roundCurrency(total);
    }

    public synchronized List<Payment> getPayments() {
        return Collections.unmodifiableList(new ArrayList<>(payments));
    }

    /**
     * Searches active tickets by vehicle number, ticket ID, or owner name.
     */
    @Override
    public synchronized List<Ticket> search(String query) {
        if (query == null || query.isBlank()) {
            return getActiveTickets();
        }
        String needle = query.trim().toLowerCase();
        return activeTicketsById.values().stream()
            .filter(t ->
                t.getVehicle().getVehicleNumber().toLowerCase().contains(needle)
                    || t.getTicketId().toLowerCase().contains(needle)
                    || t.getVehicle().getOwnerName().toLowerCase().contains(needle)
                    || t.getSlot().getSlotId().toLowerCase().contains(needle)
            )
            .sorted()
            .collect(Collectors.toList());
    }

    public synchronized void persistAll(Function<String, Optional<ParkingSlot>> slotResolver) {
        List<TicketRow> rows = new ArrayList<>();
        for (Ticket t : activeTicketsById.values()) {
            rows.add(new TicketRow(t));
        }
        for (Ticket t : completedTickets) {
            rows.add(new TicketRow(t));
        }
        try {
            createTicketRepository(slotResolver).saveAll(rows);
            paymentRepository.saveAll(payments);
        } catch (IOException ex) {
            System.err.println("Warning: Failed to save ticket/payment data: " + ex.getMessage());
        }
    }

    private CsvFileRepository<TicketRow, String> createTicketRepository(
        Function<String, Optional<ParkingSlot>> slotResolver
    ) {
        return new CsvFileRepository<>(
            ticketsCsvPath,
            "ticketId,vehicleNumber,vehicleType,ownerName,slotId,entryTime,exitTime,feePaid,active,strategyName",
            row -> {
                Ticket t = row.ticket;
                String strategy = t.getReceipt() != null ? t.getReceipt().getStrategyUsed() : "";
                return String.join(",",
                    CsvFileRepository.escapeCsv(t.getTicketId()),
                    CsvFileRepository.escapeCsv(t.getVehicle().getVehicleNumber()),
                    t.getVehicle().getVehicleType().name(),
                    CsvFileRepository.escapeCsv(t.getVehicle().getOwnerName()),
                    CsvFileRepository.escapeCsv(t.getSlot().getSlotId()),
                    t.getEntryTime().toString(),
                    t.getExitTime() == null ? "" : t.getExitTime().toString(),
                    String.valueOf(t.getFeePaid()),
                    String.valueOf(t.isActive()),
                    CsvFileRepository.escapeCsv(strategy)
                );
            },
            line -> {
                List<String> p = CsvFileRepository.parseCsvLine(line);
                String ticketId = p.get(0);
                String vehicleNumber = p.get(1);
                VehicleType vehicleType = VehicleType.valueOf(p.get(2).trim());
                String ownerName = p.get(3);
                String slotId = p.get(4);
                LocalDateTime entryTime = LocalDateTime.parse(p.get(5).trim());
                LocalDateTime exitTime = p.get(6).isBlank() ? null : LocalDateTime.parse(p.get(6).trim());
                double feePaid = Double.parseDouble(p.get(7).trim());
                boolean active = Boolean.parseBoolean(p.get(8).trim());
                String strategyName = p.size() > 9 ? p.get(9) : "Standard Hourly";

                Vehicle vehicle = VehicleFactory.createVehicle(vehicleType, vehicleNumber, ownerName);
                ParkingSlot slot = slotResolver.apply(slotId).orElseGet(() -> {
                    // Fallback synthetic slot if a historical slot was later deleted by admin
                    return new model.CompactSlot(1, 999);
                });
                return new TicketRow(new Ticket(
                    ticketId, vehicle, slot, entryTime, exitTime, feePaid, active, strategyName
                ));
            },
            row -> row.ticket.getTicketId()
        );
    }

    private static class TicketRow {
        final Ticket ticket;

        TicketRow(Ticket ticket) {
            this.ticket = ticket;
        }
    }
}
