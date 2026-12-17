# MetroSmart Parking Lot Management System

A full-stack **Parking Lot Management System** built with **pure Core Java 17+ OOP** (`com.sun.net.httpserver.HttpServer`) and a **plain HTML, CSS, and Vanilla JavaScript** frontend — with **zero external frameworks or libraries** (no Spring, Hibernate, Lombok, Gson, Jackson, Maven, Gradle, or React).

---

## Features

1. **Dashboard**: Total slots, occupied, available (free), today's revenue, per-slot-type progress bars, and a color-coded visual slot map per floor (`green` = free, `red` = occupied, `yellow` = reserved, `grey` = under maintenance).
2. **Park Vehicle**: Auto-allocates the nearest suitable free slot (exact slot type preferred first, then lowest floor & slot number) and issues a printable entry ticket.
3. **Unpark & Receipt**: Checkout by Ticket ID or Vehicle Number; computes duration and fee using configurable rates & pricing strategy, frees the slot, records payment, and displays a printable receipt.
4. **Slot & Floor Management**: Add/remove floors and slots (Admin), toggle Free / Reserved / Maintenance states, and manage pricing rates & strategy.
5. **Search & Parked List**: Search active vehicles by vehicle number, ticket ID, owner name, or slot ID.
6. **History & Filtering**: View completed tickets/payments filtered by exit date and vehicle type.
7. **Role-Based Login**: Two roles (`Admin` and `Attendant`) with distinct permissions.
8. **File Persistence**: Automatically persists floors, slots, tickets, payments, pricing, and users to CSV files in `data/` so state survives server restarts. On first launch, seeds **2 floors, 20 slots, 3 active vehicles, and 3 completed history records**.

---

## Prerequisites & How to Run

- **Java Development Kit (JDK) 17 or higher** (`javac` and `java` available on `PATH`).

### Compile & Run (Windows PowerShell)

```powershell
New-Item -ItemType Directory -Force -Path out | Out-Null
$files = Get-ChildItem -Path src -Recurse -Filter *.java | ForEach-Object { $_.FullName }
javac -d out $files
java -cp out Main
```

### Compile & Run (macOS / Linux / Git Bash)

```bash
mkdir -p out
javac -d out $(find src -name "*.java")
java -cp out Main
```

Optional custom port (default is `8080`):

```bash
java -cp out Main 9090
```

Then open **http://localhost:8080** in your browser.

### Demo Accounts

| Role | Username | Password | Permissions |
| :--- | :--- | :--- | :--- |
| **Admin** | `admin` | `admin123` | Full access (floors, slots, maintenance, pricing, park/unpark, reports) |
| **Attendant** | `attendant` | `att123` | Operational access (dashboard, park/unpark, search, history, reserve/free slots) |

---

## REST API Endpoints

All `/api/*` endpoints (except `/api/auth/login`) require header `X-Auth-Token: <token>` (or `Authorization: Bearer <token>`).

| Method | Endpoint | Permission | Description |
| :--- | :--- | :--- | :--- |
| `POST` | `/api/auth/login` | Public | Authenticate user and receive session token |
| `POST` | `/api/auth/logout` | Authenticated | Invalidate current session token |
| `GET` | `/api/auth/me` | `VIEW_DASHBOARD` | Get current user profile & permissions |
| `GET` | `/api/dashboard` | `VIEW_DASHBOARD` | Summary KPIs, revenue, type stats, floor/slot grid |
| `POST` | `/api/park` | `PARK_VEHICLE` | Allocate nearest suitable slot and create ticket |
| `POST` | `/api/unpark` | `UNPARK_VEHICLE` | Close ticket, compute fee, free slot, return receipt |
| `GET` | `/api/slots` | `VIEW_DASHBOARD` | List all floors and slots |
| `POST` | `/api/slots` | `MANAGE_SLOTS` | Add a new slot to a floor (Admin) |
| `DELETE` | `/api/slots?slotId=...` | `MANAGE_SLOTS` | Delete a non-occupied slot (Admin) |
| `PATCH` | `/api/slots/status` | `RESERVE_SLOT` / `MANAGE_MAINTENANCE` | Change slot status (`FREE`, `RESERVED`, `MAINTENANCE`) |
| `POST` | `/api/floors` | `MANAGE_FLOORS` | Add a new floor (Admin) |
| `DELETE` | `/api/floors?floorNumber=...` | `MANAGE_FLOORS` | Remove an unoccupied floor (Admin) |
| `GET` | `/api/vehicles/parked` | `SEARCH_VEHICLE` | List all currently parked vehicles |
| `GET` | `/api/vehicles/search?q=...` | `SEARCH_VEHICLE` | Search parked vehicles by plate, ticket, owner, or slot |
| `GET` | `/api/history?date=&vehicleType=` | `VIEW_HISTORY` | Filtered completed tickets & revenue |
| `GET` | `/api/pricing` | `VIEW_DASHBOARD` | View hourly rates, minimum charges, and active strategy |
| `PUT` | `/api/pricing` | `MANAGE_PRICING` | Update vehicle rates or switch pricing strategy (Admin) |

---

## UML Class Diagram

```mermaid
classDiagram
    direction TB

    class Payable {
        <<interface>>
        +calculateFee(long minutes, double rate, double minCharge) double
        +getMinimumCharge() double
        +roundCurrency(double amount)$ double
        +formatCurrency(double amount)$ String
    }

    class PricingStrategy {
        <<interface>>
        +computeFee(VehicleType type, long minutes, double rate, double minCharge) double
        +getStrategyName() String
        +billableHours(long minutes)$ long
    }

    class Searchable~T~ {
        <<interface>>
        +search(String query) List~T~
    }

    class Reportable {
        <<interface>>
        +generateSummary() Map~String, Object~
        +toReportString() String
    }

    class Vehicle {
        <<abstract>>
        -String vehicleNumber
        -String ownerName
        +getVehicleType()* VehicleType
        +calculateFee(long minutes, double rate, double minCharge) double
    }

    Vehicle <|-- Bike
    Vehicle <|-- Car
    Vehicle <|-- Truck
    Vehicle <|-- ElectricCar
    Payable <|.. Vehicle

    class ParkingSlot {
        <<abstract>>
        -String slotId
        -int floorNumber
        -int slotNumber
        -SlotStatus status
        +canFit(Vehicle vehicle)* boolean
        +getSlotType()* SlotType
        +compareTo(ParkingSlot other) int
    }

    ParkingSlot <|-- BikeSlot
    ParkingSlot <|-- CompactSlot
    ParkingSlot <|-- LargeSlot
    ParkingSlot <|-- EVSlot

    class User {
        <<abstract>>
        -String username
        -String password
        -String fullName
        -UserRole role
        +getPermissions()* Set~String~
    }

    User <|-- Admin
    User <|-- Attendant

    class Floor {
        -int floorNumber
        -String floorName
        -List~ParkingSlot~ slots
    }

    class Ticket {
        -String ticketId
        -Vehicle vehicle
        -ParkingSlot slot
        -LocalDateTime entryTime
        -LocalDateTime exitTime
        -double feePaid
        -boolean active
        +closeTicket(LocalDateTime exit, double fee, String strategy) Receipt
    }

    class Ticket_Receipt {
        <<inner class>>
        -String receiptId
        -long durationMinutes
        -double amountPaid
        -LocalDateTime issuedAt
    }

    Ticket +-- Ticket_Receipt : inner class
    Ticket o-- Vehicle : aggregation
    Ticket o-- ParkingSlot : aggregation

    class Payment {
        -String paymentId
        -String ticketId
        -double amount
    }

    Payable <|.. Payment

    class ParkingLotManager {
        <<Singleton>>
        -ParkingLotManager instance$
        -Map~Integer, Floor~ floors
        +getInstance()$ ParkingLotManager
        +parkVehicle(...) synchronized Ticket
        +unparkVehicle(String query) synchronized Receipt
    }

    Reportable <|.. ParkingLotManager
    ParkingLotManager *-- Floor : composition
    Floor *-- ParkingSlot : composition
    ParkingLotManager --> TicketService : uses
    ParkingLotManager --> PricingService : uses
    ParkingLotManager --> AuthService : uses

    Searchable <|.. TicketService
    PricingService o-- PricingStrategy : strategy
    Repository <|.. CsvFileRepository
    VehicleFactory ..> Vehicle : creates
    SlotFactory ..> ParkingSlot : creates
```

---

## OOP Concept Mapping Table (For Viva / Demo)

| OOP Concept | Where Demonstrated (Class / File) |
| :--- | :--- |
| **Encapsulation** | Private fields with validating setters/getters across `src/model/Vehicle.java`, `ParkingSlot.java`, `Floor.java`, `Ticket.java`, `Payment.java`, `User.java` |
| **Abstraction** | Abstract classes `Vehicle` (`src/model/Vehicle.java`), `ParkingSlot` (`src/model/ParkingSlot.java`), `User` (`src/model/User.java`); interfaces in `src/interfaces/` |
| **Inheritance** | `Bike`, `Car`, `Truck`, `ElectricCar` extend `Vehicle`; `BikeSlot`, `CompactSlot`, `LargeSlot`, `EVSlot` extend `ParkingSlot`; `Admin`, `Attendant` extend `User` |
| **Polymorphism (Overriding)** | `getVehicleType()` & `calculateFee()` in `Truck`/`ElectricCar`; `canFit(Vehicle)` & `getSlotType()` in `ParkingSlot` subclasses; `getPermissions()` in `Admin`/`Attendant` |
| **Polymorphism (Overloading)** | `parkVehicle(...)` 3 overloaded variants in `src/service/ParkingLotManager.java`; `findActiveTicket(...)` 2 overloaded variants in `src/service/TicketService.java`; `createVehicle(...)` in `VehicleFactory.java` |
| **Runtime Polymorphism** | `List<ParkingSlot>` in `Floor.java`; `Vehicle` references in `Ticket.java`/`VehicleFactory.java`; `User` references in `AuthService.java`; `PricingStrategy` in `PricingService.java` |
| **Interfaces (with `default` & `static`)** | `Payable` (`isZeroAmount`, `roundCurrency`, `formatCurrency`), `PricingStrategy` (`enforceMinimum`, `billableHours`), `Reportable` (`toReportLine` / `toReportString`), `Searchable<T>` in `src/interfaces/` |
| **Composition & Aggregation** | Composition: `ParkingLotManager` -> `Floor`, `Floor` -> `ParkingSlot`, `Ticket` -> `Ticket.Receipt`. Aggregation: `Ticket` -> `Vehicle` and `ParkingSlot` |
| **Enums with Fields & Methods** | `VehicleType`, `SlotType`, `SlotStatus`, `UserRole` in `src/enums/` |
| **Static & Final** | `TICKET_COUNTER` in `Ticket.java`, `PAYMENT_COUNTER` in `Payment.java`, `DEFAULT_DATA_DIR` / `PARKING_LOT_NAME` in `ParkingLotManager.java`, `DEFAULT_PORT` in `ParkingHttpServer.java` |
| **Singleton Pattern** | Double-checked locking `ParkingLotManager.getInstance()` in `src/service/ParkingLotManager.java` |
| **Strategy Pattern** | `PricingStrategy` with `StandardHourlyStrategy` and `PeakHourStrategy` in `src/service/PricingService.java` |
| **Factory Pattern** | `VehicleFactory` (`src/factory/VehicleFactory.java`) and `SlotFactory` (`src/factory/SlotFactory.java`) |
| **Custom Checked & Unchecked Exceptions** | Checked: `ParkingFullException`, `TicketNotFoundException`, `DuplicateVehicleException`. Unchecked: `InvalidVehicleException` in `src/exception/`, with `try/catch/finally` in `CsvFileRepository.java` & `ApiHandlers.java` |
| **Generics & Collections** | `Repository<T, ID>` and `CsvFileRepository<T, ID>`; `List`, `Map`, `EnumMap`, `TreeMap`, `Set`, `Optional`; `Comparable<ParkingSlot>`, `Comparable<Floor>`, `Comparable<Ticket>` |
| **Inner / Nested Class** | Non-static inner class `Ticket.Receipt` in `src/model/Ticket.java`; static nested strategies in `PricingService.java` |
| **Anonymous Inner Class & Lambdas** | Anonymous `Comparator<Ticket>` in `TicketService.sortByExitTimeDescending(...)`; lambdas in stream filters & `ParkingHttpServer` route registration |
| **Packages** | `enums`, `exception`, `interfaces`, `model`, `factory`, `repository`, `service`, `server`, plus root `Main` |
| **File Handling (I/O)** | `CsvFileRepository.java` using `java.nio.file.Files` and `BufferedReader`/`BufferedWriter` persisting `data/*.csv` |
| **Multithreading** | `synchronized` allocation/unpark/management methods in `ParkingLotManager.java` + `Executors.newFixedThreadPool` in `ParkingHttpServer.java` |
