package service;

import enums.SlotStatus;
import enums.SlotType;
import enums.VehicleType;
import exception.DuplicateVehicleException;
import exception.ParkingFullException;
import exception.TicketNotFoundException;
import factory.SlotFactory;
import factory.VehicleFactory;
import interfaces.Payable;
import interfaces.Reportable;
import java.io.IOException;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import model.Floor;
import model.ParkingSlot;
import model.Payment;
import model.Ticket;
import model.Vehicle;
import repository.CsvFileRepository;

/**
 * Central Thread-Safe Singleton managing all floors, slots, tickets, pricing, and persistence.
 * // OOP: Singleton Pattern, Composition, Multithreading (synchronized), Method Overloading, Reportable
 */
public class ParkingLotManager implements Reportable {

    // OOP: Static final configuration constants
    public static final Path DEFAULT_DATA_DIR = Paths.get("data");
    public static final String PARKING_LOT_NAME = "MetroSmart Parking Hub";

    private static volatile ParkingLotManager instance;

    private final Path dataDir;
    private final Map<Integer, Floor> floors = new TreeMap<>();
    private final TicketService ticketService;
    private final PricingService pricingService;
    private final AuthService authService;

    private final CsvFileRepository<Floor, Integer> floorRepository;
    private final CsvFileRepository<ParkingSlot, String> slotRepository;

    private ParkingLotManager(Path dataDir) {
        this.dataDir = dataDir;
        this.pricingService = new PricingService(dataDir);
        this.authService = new AuthService(dataDir);
        this.ticketService = new TicketService(dataDir);

        this.floorRepository = new CsvFileRepository<>(
            dataDir.resolve("floors.csv"),
            "floorNumber,floorName",
            floor -> floor.getFloorNumber() + "," + CsvFileRepository.escapeCsv(floor.getFloorName()),
            line -> {
                List<String> p = CsvFileRepository.parseCsvLine(line);
                return new Floor(Integer.parseInt(p.get(0).trim()), p.get(1));
            },
            Floor::getFloorNumber
        );

        this.slotRepository = new CsvFileRepository<>(
            dataDir.resolve("slots.csv"),
            "floorNumber,slotNumber,slotType,status",
            slot -> String.join(",",
                String.valueOf(slot.getFloorNumber()),
                String.valueOf(slot.getSlotNumber()),
                slot.getSlotType().name(),
                slot.getStatus().name()
            ),
            line -> {
                List<String> p = CsvFileRepository.parseCsvLine(line);
                int floorNumber = Integer.parseInt(p.get(0).trim());
                int slotNumber = Integer.parseInt(p.get(1).trim());
                SlotType type = SlotType.valueOf(p.get(2).trim());
                SlotStatus status = SlotStatus.valueOf(p.get(3).trim());
                return SlotFactory.createSlot(type, floorNumber, slotNumber, status);
            },
            ParkingSlot::getSlotId
        );

        initializeState();
    }

    /**
     * Thread-safe Singleton accessor using double-checked locking.
     */
    public static ParkingLotManager getInstance() {
        if (instance == null) {
            synchronized (ParkingLotManager.class) {
                if (instance == null) {
                    instance = new ParkingLotManager(DEFAULT_DATA_DIR);
                }
            }
        }
        return instance;
    }

    private void initializeState() {
        boolean loadedFromDisk = false;
        try {
            if (floorRepository.exists() && slotRepository.exists()) {
                for (Floor floor : floorRepository.loadAll()) {
                    floors.put(floor.getFloorNumber(), floor);
                }
                for (ParkingSlot slot : slotRepository.loadAll()) {
                    Floor floor = floors.get(slot.getFloorNumber());
                    if (floor == null) {
                        floor = new Floor(slot.getFloorNumber(), "Floor " + slot.getFloorNumber());
                        floors.put(floor.getFloorNumber(), floor);
                    }
                    // Reset any stale OCCUPIED flags before syncing active tickets
                    if (slot.getStatus() == SlotStatus.OCCUPIED) {
                        slot.releaseSlot();
                    }
                    floor.addSlot(slot);
                }
                ticketService.loadFromDisk(this::findSlotById);
                loadedFromDisk = !floors.isEmpty();
            }
        } catch (IOException ex) {
            System.err.println("Warning: Failed to load persisted parking state: " + ex.getMessage());
        }

        if (!loadedFromDisk) {
            seedSampleData();
        }
    }

    /**
     * Seeds 2 floors, 20 slots, 3 active vehicles, and 3 completed history records.
     */
    private void seedSampleData() {
        floors.clear();
        Floor floor1 = new Floor(1, "Floor 1 (Ground)");
        Floor floor2 = new Floor(2, "Floor 2 (Upper)");
        floors.put(1, floor1);
        floors.put(2, floor2);

        // 10 slots on Floor 1: 2 Bike, 4 Compact, 2 Large, 2 EV
        SlotType[] floor1Layout = {
            SlotType.BIKE, SlotType.BIKE,
            SlotType.COMPACT, SlotType.COMPACT, SlotType.COMPACT, SlotType.COMPACT,
            SlotType.LARGE, SlotType.LARGE,
            SlotType.EV, SlotType.EV
        };
        for (int i = 0; i < floor1Layout.length; i++) {
            floor1.addSlot(SlotFactory.createSlot(floor1Layout[i], 1, i + 1));
        }

        // 10 slots on Floor 2: 2 Bike, 4 Compact, 2 Large, 2 EV
        SlotType[] floor2Layout = {
            SlotType.BIKE, SlotType.BIKE,
            SlotType.COMPACT, SlotType.COMPACT, SlotType.COMPACT, SlotType.COMPACT,
            SlotType.LARGE, SlotType.LARGE,
            SlotType.EV, SlotType.EV
        };
        for (int i = 0; i < floor2Layout.length; i++) {
            floor2.addSlot(SlotFactory.createSlot(floor2Layout[i], 2, i + 1));
        }

        // Mark 1 reserved and 1 maintenance slot so all 4 colors show immediately
        floor1.findSlot("F1-S06").ifPresent(s -> s.setStatus(SlotStatus.RESERVED));
        floor2.findSlot("F2-S08").ifPresent(s -> s.setStatus(SlotStatus.MAINTENANCE));

        // Seed 3 currently parked vehicles
        seedActiveVehicle("MH12-AB-1234", VehicleType.CAR, "Rohan Sharma", LocalDateTime.now().minusMinutes(95));
        seedActiveVehicle("KA05-EV-9001", VehicleType.ELECTRIC_CAR, "Priya Nair", LocalDateTime.now().minusMinutes(45));
        seedActiveVehicle("DL04-BK-4421", VehicleType.BIKE, "Arjun Verma", LocalDateTime.now().minusMinutes(130));

        // Seed 3 completed historical tickets for today & yesterday
        seedCompletedTicket("MH01-TR-7788", VehicleType.TRUCK, "Vikram Logistics", "F1-S07",
            LocalDateTime.now().minusHours(5), LocalDateTime.now().minusHours(2));
        seedCompletedTicket("KA01-CR-3322", VehicleType.CAR, "Neha Kapoor", "F1-S04",
            LocalDateTime.now().minusHours(4), LocalDateTime.now().minusHours(2).minusMinutes(20));
        seedCompletedTicket("TN09-EV-5500", VehicleType.ELECTRIC_CAR, "Karthik Rao", "F2-S09",
            LocalDateTime.now().minusDays(1).minusHours(3), LocalDateTime.now().minusDays(1).minusHours(1));

        persistStructureAndTickets();
    }

    private void seedActiveVehicle(String number, VehicleType type, String owner, LocalDateTime entryTime) {
        try {
            Vehicle vehicle = VehicleFactory.createVehicle(type, number, owner);
            ParkingSlot slot = allocateNearestSuitableSlot(vehicle, null)
                .orElseThrow(() -> new IllegalStateException("No slot during seed for " + number));
            slot.assignVehicle(vehicle.getVehicleNumber());
            Ticket ticket = new Ticket(vehicle, slot, entryTime);
            ticketService.addActiveTicket(ticket);
        } catch (Exception ex) {
            System.err.println("Seed active vehicle skipped: " + ex.getMessage());
        }
    }

    private void seedCompletedTicket(
        String number, VehicleType type, String owner, String slotId, LocalDateTime entry, LocalDateTime exit
    ) {
        Vehicle vehicle = VehicleFactory.createVehicle(type, number, owner);
        ParkingSlot slot = findSlotById(slotId).orElse(floor1FallbackSlot());
        Ticket ticket = new Ticket(vehicle, slot, entry);
        long minutes = Ticket.computeDurationMinutes(entry, exit);
        double fee = pricingService.calculateFee(vehicle, minutes);
        String strategyName = pricingService.getActiveStrategy().getStrategyName();
        ticket.closeTicket(exit, fee, strategyName);
        Payment payment = new Payment(ticket, fee, minutes, exit, strategyName);
        ticketService.recordCheckout(ticket, payment);
    }

    private ParkingSlot floor1FallbackSlot() {
        return floors.values().iterator().next().getSlots().get(0);
    }

    // =========================================================================
    // Synchronized Core Operations (Multithreading Protection)
    // =========================================================================

    // OOP: Method Overloading Variant 1 (accepts Vehicle object)
    public synchronized Ticket parkVehicle(Vehicle vehicle) throws ParkingFullException, DuplicateVehicleException {
        return parkVehicleInternal(vehicle, null);
    }

    // OOP: Method Overloading Variant 2 (accepts raw fields)
    public synchronized Ticket parkVehicle(String vehicleNumber, VehicleType type, String ownerName)
        throws ParkingFullException, DuplicateVehicleException {
        Vehicle vehicle = VehicleFactory.createVehicle(type, vehicleNumber, ownerName);
        return parkVehicleInternal(vehicle, null);
    }

    // OOP: Method Overloading Variant 3 (accepts preferred floor)
    public synchronized Ticket parkVehicle(String vehicleNumber, VehicleType type, String ownerName, int preferredFloor)
        throws ParkingFullException, DuplicateVehicleException {
        Vehicle vehicle = VehicleFactory.createVehicle(type, vehicleNumber, ownerName);
        return parkVehicleInternal(vehicle, preferredFloor);
    }

    private Ticket parkVehicleInternal(Vehicle vehicle, Integer preferredFloor)
        throws ParkingFullException, DuplicateVehicleException {
        if (ticketService.isVehicleParked(vehicle.getVehicleNumber())) {
            throw new DuplicateVehicleException(
                "Vehicle " + vehicle.getVehicleNumber() + " is already parked inside the lot."
            );
        }

        ParkingSlot allocated = allocateNearestSuitableSlot(vehicle, preferredFloor)
            .orElseThrow(() -> new ParkingFullException(
                "No free compatible slot available for " + vehicle.getVehicleType().getDisplayName() + "."
            ));

        allocated.assignVehicle(vehicle.getVehicleNumber());
        Ticket ticket = new Ticket(vehicle, allocated, LocalDateTime.now());
        ticketService.addActiveTicket(ticket);
        persistStructureAndTickets();
        return ticket;
    }

    /**
     * Finds the nearest suitable FREE slot.
     * Priority: exact/preferred slot type first (e.g. EV -> EVSlot, Bike -> BikeSlot),
     * then lowest floor (or preferred floor first), then lowest slot number.
     */
    private Optional<ParkingSlot> allocateNearestSuitableSlot(Vehicle vehicle, Integer preferredFloor) {
        List<SlotType> preferenceOrder = getSlotPreferenceOrder(vehicle.getVehicleType());

        List<Floor> orderedFloors = new ArrayList<>(floors.values());
        if (preferredFloor != null) {
            orderedFloors.sort((a, b) -> {
                boolean aPref = a.getFloorNumber() == preferredFloor;
                boolean bPref = b.getFloorNumber() == preferredFloor;
                if (aPref != bPref) {
                    return aPref ? -1 : 1;
                }
                return a.compareTo(b);
            });
        }

        for (SlotType preferredSlotType : preferenceOrder) {
            for (Floor floor : orderedFloors) {
                for (ParkingSlot slot : floor.getSlots()) {
                    if (slot.getSlotType() == preferredSlotType && slot.isAvailableFor(vehicle)) {
                        return Optional.of(slot);
                    }
                }
            }
        }
        return Optional.empty();
    }

    private List<SlotType> getSlotPreferenceOrder(VehicleType vehicleType) {
        return switch (vehicleType) {
            case BIKE -> List.of(SlotType.BIKE, SlotType.COMPACT);
            case ELECTRIC_CAR -> List.of(SlotType.EV, SlotType.COMPACT, SlotType.LARGE);
            case CAR -> List.of(SlotType.COMPACT, SlotType.LARGE);
            case TRUCK -> List.of(SlotType.LARGE);
        };
    }

    public synchronized Ticket.Receipt unparkVehicle(String ticketIdOrVehicleNumber) throws TicketNotFoundException {
        if (ticketIdOrVehicleNumber == null || ticketIdOrVehicleNumber.isBlank()) {
            throw new TicketNotFoundException("Please provide a Ticket ID or Vehicle Number.");
        }

        Ticket ticket = ticketService.findActiveTicket(ticketIdOrVehicleNumber, true)
            .orElseThrow(() -> new TicketNotFoundException(
                "No active parked vehicle or ticket found matching '" + ticketIdOrVehicleNumber + "'."
            ));

        LocalDateTime exitTime = LocalDateTime.now();
        long durationMinutes = Ticket.computeDurationMinutes(ticket.getEntryTime(), exitTime);
        double fee = pricingService.calculateFee(ticket.getVehicle(), durationMinutes);
        String strategyName = pricingService.getActiveStrategy().getStrategyName();

        Ticket.Receipt receipt = ticket.closeTicket(exitTime, fee, strategyName);
        ticket.getSlot().releaseSlot();

        Payment payment = new Payment(ticket, fee, durationMinutes, exitTime, strategyName);
        ticketService.recordCheckout(ticket, payment);
        persistStructureAndTickets();
        return receipt;
    }

    public synchronized Floor addFloor(int floorNumber, String floorName) {
        if (floors.containsKey(floorNumber)) {
            throw new IllegalArgumentException("Floor " + floorNumber + " already exists.");
        }
        Floor floor = new Floor(floorNumber, floorName);
        floors.put(floorNumber, floor);
        persistStructureAndTickets();
        return floor;
    }

    public synchronized boolean removeFloor(int floorNumber) {
        Floor floor = floors.get(floorNumber);
        if (floor == null) {
            return false;
        }
        boolean hasOccupied = floor.getSlots().stream().anyMatch(s -> s.getStatus() == SlotStatus.OCCUPIED);
        if (hasOccupied) {
            throw new IllegalStateException("Cannot remove Floor " + floorNumber + " while slots are occupied.");
        }
        floors.remove(floorNumber);
        persistStructureAndTickets();
        return true;
    }

    public synchronized ParkingSlot addSlot(int floorNumber, SlotType slotType) {
        Floor floor = floors.get(floorNumber);
        if (floor == null) {
            throw new IllegalArgumentException("Floor " + floorNumber + " does not exist.");
        }
        int nextNumber = floor.getNextSlotNumber();
        ParkingSlot slot = SlotFactory.createSlot(slotType, floorNumber, nextNumber);
        floor.addSlot(slot);
        persistStructureAndTickets();
        return slot;
    }

    public synchronized boolean removeSlot(String slotId) {
        for (Floor floor : floors.values()) {
            if (floor.findSlot(slotId).isPresent()) {
                boolean removed = floor.removeSlot(slotId);
                if (removed) {
                    persistStructureAndTickets();
                }
                return removed;
            }
        }
        return false;
    }

    public synchronized ParkingSlot updateSlotStatus(String slotId, SlotStatus newStatus) {
        ParkingSlot slot = findSlotById(slotId)
            .orElseThrow(() -> new IllegalArgumentException("Slot " + slotId + " not found."));
        if (slot.getStatus() == SlotStatus.OCCUPIED) {
            throw new IllegalStateException("Slot " + slotId + " is currently occupied. Unpark the vehicle first.");
        }
        if (newStatus == SlotStatus.OCCUPIED) {
            throw new IllegalArgumentException("Cannot manually set slot to OCCUPIED. Use Park Vehicle instead.");
        }
        slot.setStatus(newStatus);
        persistStructureAndTickets();
        return slot;
    }

    public synchronized Optional<ParkingSlot> findSlotById(String slotId) {
        for (Floor floor : floors.values()) {
            Optional<ParkingSlot> found = floor.findSlot(slotId);
            if (found.isPresent()) {
                return found;
            }
        }
        return Optional.empty();
    }

    public synchronized List<Floor> getFloors() {
        return Collections.unmodifiableList(new ArrayList<>(floors.values()));
    }

    public TicketService getTicketService() {
        return ticketService;
    }

    public PricingService getPricingService() {
        return pricingService;
    }

    public AuthService getAuthService() {
        return authService;
    }

    @Override
    public synchronized Map<String, Object> generateSummary() {
        int totalSlots = 0;
        int freeSlots = 0;
        int occupiedSlots = 0;
        int reservedSlots = 0;
        int maintenanceSlots = 0;

        Map<SlotType, Integer> totalByType = new EnumMap<>(SlotType.class);
        Map<SlotType, Integer> occupiedByType = new EnumMap<>(SlotType.class);
        for (SlotType type : SlotType.values()) {
            totalByType.put(type, 0);
            occupiedByType.put(type, 0);
        }

        for (Floor floor : floors.values()) {
            for (ParkingSlot slot : floor.getSlots()) {
                totalSlots++;
                totalByType.put(slot.getSlotType(), totalByType.get(slot.getSlotType()) + 1);
                switch (slot.getStatus()) {
                    case FREE -> freeSlots++;
                    case OCCUPIED -> {
                        occupiedSlots++;
                        occupiedByType.put(slot.getSlotType(), occupiedByType.get(slot.getSlotType()) + 1);
                    }
                    case RESERVED -> reservedSlots++;
                    case MAINTENANCE -> maintenanceSlots++;
                }
            }
        }

        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("lotName", PARKING_LOT_NAME);
        summary.put("totalFloors", floors.size());
        summary.put("totalSlots", totalSlots);
        summary.put("freeSlots", freeSlots);
        summary.put("occupiedSlots", occupiedSlots);
        summary.put("reservedSlots", reservedSlots);
        summary.put("maintenanceSlots", maintenanceSlots);
        summary.put("todaysRevenue", Payable.roundCurrency(ticketService.getTodaysRevenue()));
        summary.put("totalRevenue", Payable.roundCurrency(ticketService.getTotalRevenue()));
        summary.put("totalByType", totalByType);
        summary.put("occupiedByType", occupiedByType);
        return summary;
    }

    private void persistStructureAndTickets() {
        try {
            floorRepository.saveAll(new ArrayList<>(floors.values()));
            List<ParkingSlot> allSlots = new ArrayList<>();
            for (Floor floor : floors.values()) {
                allSlots.addAll(floor.getSlots());
            }
            slotRepository.saveAll(allSlots);
            ticketService.persistAll(this::findSlotById);
        } catch (IOException ex) {
            System.err.println("Warning: Failed to persist data files: " + ex.getMessage());
        }
    }
}
