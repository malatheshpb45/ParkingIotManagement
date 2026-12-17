package server;

import com.sun.net.httpserver.HttpExchange;
import enums.SlotStatus;
import enums.SlotType;
import enums.VehicleType;
import exception.DuplicateVehicleException;
import exception.InvalidVehicleException;
import exception.ParkingFullException;
import exception.TicketNotFoundException;
import interfaces.Payable;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import model.Floor;
import model.ParkingSlot;
import model.Ticket;
import model.User;
import service.AuthService;
import service.ParkingLotManager;
import service.PricingService;
import service.TicketService;

/**
 * REST API & static file request handlers for the built-in JDK HttpServer.
 * // OOP: Separation of Concerns (Controller/Handler layer) + Exception Handling (try/catch/finally)
 */
public class ApiHandlers {

    private static final Path WEB_ROOT = Paths.get("web").toAbsolutePath().normalize();

    private final ParkingLotManager manager;
    private final AuthService authService;
    private final TicketService ticketService;
    private final PricingService pricingService;

    public ApiHandlers(ParkingLotManager manager) {
        this.manager = manager;
        this.authService = manager.getAuthService();
        this.ticketService = manager.getTicketService();
        this.pricingService = manager.getPricingService();
    }

    // =========================================================================
    // Authentication Endpoints
    // =========================================================================

    public void handleLogin(HttpExchange exchange) throws IOException {
        if (!requireMethod(exchange, "POST")) return;
        try {
            Map<String, Object> body = readJsonBody(exchange);
            String username = JsonUtil.getString(body, "username");
            String password = JsonUtil.getString(body, "password");

            Optional<AuthService.LoginSession> sessionOpt = authService.login(username, password);
            if (sessionOpt.isEmpty()) {
                sendError(exchange, 401, "Invalid username or password.");
                return;
            }

            AuthService.LoginSession session = sessionOpt.get();
            Map<String, Object> res = JsonUtil.map();
            res.put("token", session.getToken());
            res.put("user", serializeUser(session.getUser()));
            sendJson(exchange, 200, res);
        } catch (IllegalArgumentException ex) {
            sendError(exchange, 400, ex.getMessage());
        }
    }

    public void handleLogout(HttpExchange exchange) throws IOException {
        if (!requireMethod(exchange, "POST")) return;
        String token = extractToken(exchange);
        authService.logout(token);
        Map<String, Object> res = JsonUtil.map();
        res.put("message", "Logged out successfully.");
        sendJson(exchange, 200, res);
    }

    public void handleMe(HttpExchange exchange) throws IOException {
        if (!requireMethod(exchange, "GET")) return;
        try {
            User user = authService.requirePermission(extractToken(exchange), "VIEW_DASHBOARD");
            sendJson(exchange, 200, serializeUser(user));
        } catch (SecurityException ex) {
            handleSecurityException(exchange, ex);
        }
    }

    // =========================================================================
    // Dashboard & Reporting
    // =========================================================================

    public void handleDashboard(HttpExchange exchange) throws IOException {
        if (!requireMethod(exchange, "GET")) return;
        try {
            authService.requirePermission(extractToken(exchange), "VIEW_DASHBOARD");
            Map<String, Object> summary = manager.generateSummary();

            List<Map<String, Object>> floorData = new ArrayList<>();
            for (Floor floor : manager.getFloors()) {
                floorData.add(serializeFloor(floor));
            }

            List<Map<String, Object>> slotTypeBreakdown = new ArrayList<>();
            @SuppressWarnings("unchecked")
            Map<SlotType, Integer> totalByType = (Map<SlotType, Integer>) summary.get("totalByType");
            @SuppressWarnings("unchecked")
            Map<SlotType, Integer> occupiedByType = (Map<SlotType, Integer>) summary.get("occupiedByType");
            for (SlotType type : SlotType.values()) {
                Map<String, Object> row = JsonUtil.map();
                row.put("type", type.name());
                row.put("displayName", type.getDisplayName());
                row.put("total", totalByType.getOrDefault(type, 0));
                row.put("occupied", occupiedByType.getOrDefault(type, 0));
                slotTypeBreakdown.add(row);
            }

            Map<String, Object> response = JsonUtil.map();
            response.put("lotName", summary.get("lotName"));
            response.put("totalFloors", summary.get("totalFloors"));
            response.put("totalSlots", summary.get("totalSlots"));
            response.put("freeSlots", summary.get("freeSlots"));
            response.put("occupiedSlots", summary.get("occupiedSlots"));
            response.put("reservedSlots", summary.get("reservedSlots"));
            response.put("maintenanceSlots", summary.get("maintenanceSlots"));
            response.put("todaysRevenue", summary.get("todaysRevenue"));
            response.put("totalRevenue", summary.get("totalRevenue"));
            response.put("activeStrategy", pricingService.getActiveStrategy().getStrategyName());
            response.put("activeVehiclesCount", ticketService.getActiveTickets().size());
            response.put("floors", floorData);
            response.put("slotTypeStats", slotTypeBreakdown);
            sendJson(exchange, 200, response);
        } catch (SecurityException ex) {
            handleSecurityException(exchange, ex);
        }
    }

    // =========================================================================
    // Park & Unpark Operations
    // =========================================================================

    public void handlePark(HttpExchange exchange) throws IOException {
        if (!requireMethod(exchange, "POST")) return;
        try {
            authService.requirePermission(extractToken(exchange), "PARK_VEHICLE");
            Map<String, Object> body = readJsonBody(exchange);
            String vehicleNumber = JsonUtil.getString(body, "vehicleNumber");
            String typeStr = JsonUtil.getString(body, "vehicleType");
            String ownerName = JsonUtil.getString(body, "ownerName");
            Integer preferredFloor = JsonUtil.getInt(body, "preferredFloor");

            VehicleType type = VehicleType.fromString(typeStr);
            Ticket ticket = preferredFloor != null && preferredFloor > 0
                ? manager.parkVehicle(vehicleNumber, type, ownerName, preferredFloor)
                : manager.parkVehicle(vehicleNumber, type, ownerName);

            Map<String, Object> res = JsonUtil.map();
            res.put("message", "Vehicle parked successfully.");
            res.put("ticket", serializeTicket(ticket));
            sendJson(exchange, 201, res);
        } catch (SecurityException ex) {
            handleSecurityException(exchange, ex);
        } catch (InvalidVehicleException | IllegalArgumentException ex) {
            sendError(exchange, 400, ex.getMessage());
        } catch (DuplicateVehicleException ex) {
            sendError(exchange, 409, ex.getMessage());
        } catch (ParkingFullException ex) {
            sendError(exchange, 409, ex.getMessage());
        }
    }

    public void handleUnpark(HttpExchange exchange) throws IOException {
        if (!requireMethod(exchange, "POST")) return;
        try {
            authService.requirePermission(extractToken(exchange), "UNPARK_VEHICLE");
            Map<String, Object> body = readJsonBody(exchange);
            String query = JsonUtil.getString(body, "query");

            Ticket.Receipt receipt = manager.unparkVehicle(query);
            Map<String, Object> res = JsonUtil.map();
            res.put("message", "Vehicle unparked successfully.");
            res.put("receipt", serializeReceipt(receipt));
            sendJson(exchange, 200, res);
        } catch (SecurityException ex) {
            handleSecurityException(exchange, ex);
        } catch (TicketNotFoundException ex) {
            sendError(exchange, 404, ex.getMessage());
        } catch (IllegalArgumentException ex) {
            sendError(exchange, 400, ex.getMessage());
        }
    }

    // =========================================================================
    // Slot & Floor Management
    // =========================================================================

    public void handleSlots(HttpExchange exchange) throws IOException {
        String method = exchange.getRequestMethod().toUpperCase();
        try {
            switch (method) {
                case "GET" -> {
                    authService.requirePermission(extractToken(exchange), "VIEW_DASHBOARD");
                    List<Map<String, Object>> floorList = new ArrayList<>();
                    for (Floor floor : manager.getFloors()) {
                        floorList.add(serializeFloor(floor));
                    }
                    Map<String, Object> res = JsonUtil.map();
                    res.put("floors", floorList);
                    sendJson(exchange, 200, res);
                }
                case "POST" -> {
                    authService.requirePermission(extractToken(exchange), "MANAGE_SLOTS");
                    Map<String, Object> body = readJsonBody(exchange);
                    Integer floorNumber = JsonUtil.getInt(body, "floorNumber");
                    String slotTypeStr = JsonUtil.getString(body, "slotType");
                    if (floorNumber == null) {
                        sendError(exchange, 400, "floorNumber is required.");
                        return;
                    }
                    ParkingSlot created = manager.addSlot(floorNumber, SlotType.fromString(slotTypeStr));
                    Map<String, Object> res = JsonUtil.map();
                    res.put("message", "Slot " + created.getSlotId() + " added.");
                    res.put("slot", serializeSlot(created));
                    sendJson(exchange, 201, res);
                }
                case "DELETE" -> {
                    authService.requirePermission(extractToken(exchange), "MANAGE_SLOTS");
                    Map<String, String> params = parseQueryParams(exchange.getRequestURI().getRawQuery());
                    String slotId = params.get("slotId");
                    if (slotId == null || slotId.isBlank()) {
                        sendError(exchange, 400, "slotId query parameter is required.");
                        return;
                    }
                    boolean removed = manager.removeSlot(slotId);
                    if (!removed) {
                        sendError(exchange, 404, "Slot " + slotId + " not found.");
                        return;
                    }
                    Map<String, Object> res = JsonUtil.map();
                    res.put("message", "Slot " + slotId + " removed.");
                    sendJson(exchange, 200, res);
                }
                default -> sendError(exchange, 405, "Method not allowed.");
            }
        } catch (SecurityException ex) {
            handleSecurityException(exchange, ex);
        } catch (IllegalArgumentException | IllegalStateException ex) {
            sendError(exchange, 400, ex.getMessage());
        }
    }

    public void handleSlotStatus(HttpExchange exchange) throws IOException {
        String method = exchange.getRequestMethod().toUpperCase();
        if (!"PATCH".equals(method) && !"PUT".equals(method) && !"POST".equals(method)) {
            sendError(exchange, 405, "Method not allowed. Use PATCH or PUT.");
            return;
        }
        try {
            Map<String, Object> body = readJsonBody(exchange);
            String slotId = JsonUtil.getString(body, "slotId");
            String statusStr = JsonUtil.getString(body, "status");
            SlotStatus targetStatus = SlotStatus.fromString(statusStr);

            if (targetStatus == SlotStatus.MAINTENANCE) {
                authService.requirePermission(extractToken(exchange), "MANAGE_MAINTENANCE");
            } else {
                authService.requirePermission(extractToken(exchange), "RESERVE_SLOT");
            }

            ParkingSlot updated = manager.updateSlotStatus(slotId, targetStatus);
            Map<String, Object> res = JsonUtil.map();
            res.put("message", "Slot " + updated.getSlotId() + " status updated to " + updated.getStatus().getDisplayName() + ".");
            res.put("slot", serializeSlot(updated));
            sendJson(exchange, 200, res);
        } catch (SecurityException ex) {
            handleSecurityException(exchange, ex);
        } catch (IllegalArgumentException | IllegalStateException ex) {
            sendError(exchange, 400, ex.getMessage());
        }
    }

    public void handleFloors(HttpExchange exchange) throws IOException {
        String method = exchange.getRequestMethod().toUpperCase();
        try {
            switch (method) {
                case "POST" -> {
                    authService.requirePermission(extractToken(exchange), "MANAGE_FLOORS");
                    Map<String, Object> body = readJsonBody(exchange);
                    Integer floorNumber = JsonUtil.getInt(body, "floorNumber");
                    String floorName = JsonUtil.getString(body, "floorName");
                    if (floorNumber == null || floorNumber <= 0) {
                        sendError(exchange, 400, "A positive floorNumber is required.");
                        return;
                    }
                    Floor floor = manager.addFloor(floorNumber, floorName);
                    Map<String, Object> res = JsonUtil.map();
                    res.put("message", "Floor " + floor.getFloorNumber() + " added.");
                    res.put("floor", serializeFloor(floor));
                    sendJson(exchange, 201, res);
                }
                case "DELETE" -> {
                    authService.requirePermission(extractToken(exchange), "MANAGE_FLOORS");
                    Map<String, String> params = parseQueryParams(exchange.getRequestURI().getRawQuery());
                    String numStr = params.get("floorNumber");
                    if (numStr == null || numStr.isBlank()) {
                        sendError(exchange, 400, "floorNumber query parameter is required.");
                        return;
                    }
                    int floorNumber = Integer.parseInt(numStr);
                    boolean removed = manager.removeFloor(floorNumber);
                    if (!removed) {
                        sendError(exchange, 404, "Floor " + floorNumber + " not found.");
                        return;
                    }
                    Map<String, Object> res = JsonUtil.map();
                    res.put("message", "Floor " + floorNumber + " removed.");
                    sendJson(exchange, 200, res);
                }
                default -> sendError(exchange, 405, "Method not allowed.");
            }
        } catch (SecurityException ex) {
            handleSecurityException(exchange, ex);
        } catch (IllegalArgumentException | IllegalStateException ex) {
            sendError(exchange, 400, ex.getMessage());
        }
    }

    // =========================================================================
    // Vehicle Search & Parked List
    // =========================================================================

    public void handleParkedVehicles(HttpExchange exchange) throws IOException {
        if (!requireMethod(exchange, "GET")) return;
        try {
            authService.requirePermission(extractToken(exchange), "SEARCH_VEHICLE");
            List<Map<String, Object>> tickets = new ArrayList<>();
            for (Ticket ticket : ticketService.getActiveTickets()) {
                tickets.add(serializeTicket(ticket));
            }
            Map<String, Object> res = JsonUtil.map();
            res.put("vehicles", tickets);
            sendJson(exchange, 200, res);
        } catch (SecurityException ex) {
            handleSecurityException(exchange, ex);
        }
    }

    public void handleSearchVehicles(HttpExchange exchange) throws IOException {
        if (!requireMethod(exchange, "GET")) return;
        try {
            authService.requirePermission(extractToken(exchange), "SEARCH_VEHICLE");
            Map<String, String> params = parseQueryParams(exchange.getRequestURI().getRawQuery());
            String query = params.getOrDefault("q", "");
            List<Map<String, Object>> matches = new ArrayList<>();
            for (Ticket ticket : ticketService.search(query)) {
                matches.add(serializeTicket(ticket));
            }
            Map<String, Object> res = JsonUtil.map();
            res.put("query", query);
            res.put("results", matches);
            sendJson(exchange, 200, res);
        } catch (SecurityException ex) {
            handleSecurityException(exchange, ex);
        }
    }

    // =========================================================================
    // History & Pricing
    // =========================================================================

    public void handleHistory(HttpExchange exchange) throws IOException {
        if (!requireMethod(exchange, "GET")) return;
        try {
            authService.requirePermission(extractToken(exchange), "VIEW_HISTORY");
            Map<String, String> params = parseQueryParams(exchange.getRequestURI().getRawQuery());

            String dateStr = params.get("date");
            String typeStr = params.get("vehicleType");
            LocalDate dateFilter = (dateStr != null && !dateStr.isBlank()) ? LocalDate.parse(dateStr.trim()) : null;
            VehicleType typeFilter = (typeStr != null && !typeStr.isBlank() && !"ALL".equalsIgnoreCase(typeStr))
                ? VehicleType.fromString(typeStr)
                : null;

            List<Ticket> history = ticketService.filterHistory(dateFilter, typeFilter);
            List<Map<String, Object>> records = new ArrayList<>();
            double filteredRevenue = 0.0;
            for (Ticket ticket : history) {
                records.add(serializeTicket(ticket));
                filteredRevenue += ticket.getFeePaid();
            }

            Map<String, Object> res = JsonUtil.map();
            res.put("records", records);
            res.put("count", records.size());
            res.put("filteredRevenue", Payable.roundCurrency(filteredRevenue));
            sendJson(exchange, 200, res);
        } catch (SecurityException ex) {
            handleSecurityException(exchange, ex);
        } catch (Exception ex) {
            sendError(exchange, 400, "Invalid filter parameters: " + ex.getMessage());
        }
    }

    public void handlePricing(HttpExchange exchange) throws IOException {
        String method = exchange.getRequestMethod().toUpperCase();
        try {
            if ("GET".equals(method)) {
                authService.requirePermission(extractToken(exchange), "VIEW_DASHBOARD");
                List<Map<String, Object>> rates = new ArrayList<>();
                for (VehicleType type : VehicleType.values()) {
                    Map<String, Object> row = JsonUtil.map();
                    row.put("vehicleType", type.name());
                    row.put("displayName", type.getDisplayName());
                    row.put("hourlyRate", pricingService.getHourlyRate(type));
                    row.put("minimumCharge", pricingService.getMinimumCharge(type));
                    rates.add(row);
                }
                Map<String, Object> res = JsonUtil.map();
                res.put("rates", rates);
                res.put("activeStrategy", pricingService.getActiveStrategy().getStrategyName());
                sendJson(exchange, 200, res);
            } else if ("PUT".equals(method) || "POST".equals(method)) {
                authService.requirePermission(extractToken(exchange), "MANAGE_PRICING");
                Map<String, Object> body = readJsonBody(exchange);
                String strategy = JsonUtil.getString(body, "strategy");
                if (strategy != null && !strategy.isBlank()) {
                    pricingService.setStrategy(strategy);
                }
                String typeStr = JsonUtil.getString(body, "vehicleType");
                if (typeStr != null && !typeStr.isBlank()) {
                    Double hourlyRate = JsonUtil.getDouble(body, "hourlyRate");
                    Double minCharge = JsonUtil.getDouble(body, "minimumCharge");
                    if (hourlyRate == null || minCharge == null) {
                        sendError(exchange, 400, "hourlyRate and minimumCharge are required.");
                        return;
                    }
                    pricingService.updateRate(VehicleType.fromString(typeStr), hourlyRate, minCharge);
                }
                Map<String, Object> res = JsonUtil.map();
                res.put("message", "Pricing configuration updated.");
                res.put("activeStrategy", pricingService.getActiveStrategy().getStrategyName());
                sendJson(exchange, 200, res);
            } else {
                sendError(exchange, 405, "Method not allowed.");
            }
        } catch (SecurityException ex) {
            handleSecurityException(exchange, ex);
        } catch (IllegalArgumentException ex) {
            sendError(exchange, 400, ex.getMessage());
        }
    }

    // =========================================================================
    // Static Frontend Serving
    // =========================================================================

    public void handleStatic(HttpExchange exchange) throws IOException {
        if (!"GET".equalsIgnoreCase(exchange.getRequestMethod())) {
            sendError(exchange, 405, "Method not allowed.");
            return;
        }
        String rawPath = exchange.getRequestURI().getPath();
        if (rawPath == null || "/".equals(rawPath)) {
            rawPath = "/index.html";
        }
        String relative = rawPath.startsWith("/") ? rawPath.substring(1) : rawPath;
        Path target = WEB_ROOT.resolve(relative).normalize();
        if (!target.startsWith(WEB_ROOT) || !Files.exists(target) || Files.isDirectory(target)) {
            sendError(exchange, 404, "Page or asset not found: " + rawPath);
            return;
        }

        byte[] bytes = Files.readAllBytes(target);
        exchange.getResponseHeaders().set("Content-Type", detectContentType(target.toString()));
        exchange.sendResponseHeaders(200, bytes.length);
        try (OutputStream out = exchange.getResponseBody()) {
            out.write(bytes);
        }
    }

    // =========================================================================
    // Serialization & HTTP Helpers
    // =========================================================================

    private Map<String, Object> serializeUser(User user) {
        Map<String, Object> map = JsonUtil.map();
        map.put("username", user.getUsername());
        map.put("fullName", user.getFullName());
        map.put("role", user.getRole().name());
        map.put("roleDisplay", user.getRole().getDisplayName());
        map.put("permissions", new ArrayList<>(user.getPermissions()));
        map.put("description", user.getAccessScopeDescription());
        return map;
    }

    private Map<String, Object> serializeFloor(Floor floor) {
        Map<String, Object> map = JsonUtil.map();
        map.put("floorNumber", floor.getFloorNumber());
        map.put("floorName", floor.getFloorName());
        map.put("totalSlots", floor.getSlots().size());
        map.put("freeSlots", floor.countByStatus(SlotStatus.FREE));
        map.put("occupiedSlots", floor.countByStatus(SlotStatus.OCCUPIED));
        map.put("reservedSlots", floor.countByStatus(SlotStatus.RESERVED));
        map.put("maintenanceSlots", floor.countByStatus(SlotStatus.MAINTENANCE));

        List<Map<String, Object>> slotMaps = new ArrayList<>();
        for (ParkingSlot slot : floor.getSlots()) {
            slotMaps.add(serializeSlot(slot));
        }
        map.put("slots", slotMaps);
        return map;
    }

    private Map<String, Object> serializeSlot(ParkingSlot slot) {
        Map<String, Object> map = JsonUtil.map();
        map.put("slotId", slot.getSlotId());
        map.put("floorNumber", slot.getFloorNumber());
        map.put("slotNumber", slot.getSlotNumber());
        map.put("slotType", slot.getSlotType().name());
        map.put("slotTypeDisplay", slot.getSlotType().getDisplayName());
        map.put("status", slot.getStatus().name());
        map.put("statusDisplay", slot.getStatus().getDisplayName());
        map.put("cssClass", slot.getStatus().getCssClass());
        map.put("occupiedBy", slot.getOccupiedByVehicleNumber());
        return map;
    }

    private Map<String, Object> serializeTicket(Ticket ticket) {
        Map<String, Object> map = JsonUtil.map();
        map.put("ticketId", ticket.getTicketId());
        map.put("vehicleNumber", ticket.getVehicle().getVehicleNumber());
        map.put("vehicleType", ticket.getVehicle().getVehicleType().name());
        map.put("vehicleTypeDisplay", ticket.getVehicle().getVehicleType().getDisplayName());
        map.put("ownerName", ticket.getVehicle().getOwnerName());
        map.put("slotId", ticket.getSlot().getSlotId());
        map.put("slotType", ticket.getSlot().getSlotType().getDisplayName());
        map.put("floorNumber", ticket.getSlot().getFloorNumber());
        map.put("entryTime", ticket.getEntryTime().format(Ticket.DISPLAY_FORMAT));
        map.put("exitTime", ticket.getExitTime() == null ? "" : ticket.getExitTime().format(Ticket.DISPLAY_FORMAT));
        map.put("feePaid", Payable.roundCurrency(ticket.getFeePaid()));
        map.put("active", ticket.isActive());
        if (ticket.getReceipt() != null) {
            map.put("receipt", serializeReceipt(ticket.getReceipt()));
        }
        return map;
    }

    private Map<String, Object> serializeReceipt(Ticket.Receipt receipt) {
        Map<String, Object> map = JsonUtil.map();
        map.put("receiptId", receipt.getReceiptId());
        map.put("ticketId", receipt.getTicketId());
        map.put("vehicleNumber", receipt.getVehicleNumber());
        map.put("ownerName", receipt.getOwnerName());
        map.put("slotId", receipt.getSlotId());
        map.put("durationMinutes", receipt.getDurationMinutes());
        map.put("amountPaid", Payable.roundCurrency(receipt.getAmountPaid()));
        map.put("issuedAt", receipt.getIssuedAt().format(Ticket.DISPLAY_FORMAT));
        map.put("strategyUsed", receipt.getStrategyUsed());
        map.put("printableText", receipt.formatPrintableReceipt());
        return map;
    }

    private boolean requireMethod(HttpExchange exchange, String expected) throws IOException {
        if (!expected.equalsIgnoreCase(exchange.getRequestMethod())) {
            sendError(exchange, 405, "Method not allowed. Expected " + expected + ".");
            return false;
        }
        return true;
    }

    private String extractToken(HttpExchange exchange) {
        String customHeader = exchange.getRequestHeaders().getFirst("X-Auth-Token");
        if (customHeader != null && !customHeader.isBlank()) {
            return customHeader.trim();
        }
        String authHeader = exchange.getRequestHeaders().getFirst("Authorization");
        if (authHeader != null && authHeader.toLowerCase().startsWith("bearer ")) {
            return authHeader.substring(7).trim();
        }
        return null;
    }

    private Map<String, Object> readJsonBody(HttpExchange exchange) throws IOException {
        InputStream in = exchange.getRequestBody();
        byte[] bytes = in.readAllBytes();
        String raw = new String(bytes, StandardCharsets.UTF_8);
        return JsonUtil.parseObject(raw);
    }

    private Map<String, String> parseQueryParams(String rawQuery) {
        Map<String, String> params = new LinkedHashMap<>();
        if (rawQuery == null || rawQuery.isBlank()) {
            return params;
        }
        for (String pair : rawQuery.split("&")) {
            int idx = pair.indexOf('=');
            if (idx > 0) {
                String key = URLDecoder.decode(pair.substring(0, idx), StandardCharsets.UTF_8);
                String value = URLDecoder.decode(pair.substring(idx + 1), StandardCharsets.UTF_8);
                params.put(key, value);
            }
        }
        return params;
    }

    private void handleSecurityException(HttpExchange exchange, SecurityException ex) throws IOException {
        String msg = ex.getMessage() == null ? "Unauthorized" : ex.getMessage();
        int status = msg.startsWith("FORBIDDEN") ? 403 : 401;
        sendError(exchange, status, msg);
    }

    private void sendError(HttpExchange exchange, int statusCode, String message) throws IOException {
        Map<String, Object> error = JsonUtil.map();
        error.put("error", message);
        sendJson(exchange, statusCode, error);
    }

    private void sendJson(HttpExchange exchange, int statusCode, Object payload) throws IOException {
        byte[] bytes = JsonUtil.toJson(payload).getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        exchange.getResponseHeaders().set("Cache-Control", "no-store");
        exchange.sendResponseHeaders(statusCode, bytes.length);
        try (OutputStream out = exchange.getResponseBody()) {
            out.write(bytes);
        }
    }

    private String detectContentType(String filename) {
        String lower = filename.toLowerCase();
        if (lower.endsWith(".html")) return "text/html; charset=utf-8";
        if (lower.endsWith(".css")) return "text/css; charset=utf-8";
        if (lower.endsWith(".js")) return "application/javascript; charset=utf-8";
        if (lower.endsWith(".json")) return "application/json; charset=utf-8";
        if (lower.endsWith(".svg")) return "image/svg+xml";
        if (lower.endsWith(".png")) return "image/png";
        return "application/octet-stream";
    }
}
