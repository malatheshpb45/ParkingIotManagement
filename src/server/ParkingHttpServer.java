package server;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import service.ParkingLotManager;

/**
 * Configures and launches the built-in JDK HttpServer with a thread pool.
 * // OOP: Built-in com.sun.net.httpserver.HttpServer + Multithreading ExecutorService + Lambdas
 */
public class ParkingHttpServer {

    // OOP: Static final server constants
    public static final int DEFAULT_PORT = 8080;
    private static final int THREAD_POOL_SIZE = 8;

    private final int port;
    private HttpServer server;
    private ExecutorService executor;

    public ParkingHttpServer(int port) {
        this.port = port;
    }

    public void start() throws IOException {
        ParkingLotManager manager = ParkingLotManager.getInstance();
        ApiHandlers handlers = new ApiHandlers(manager);

        server = HttpServer.create(new InetSocketAddress(port), 0);
        executor = Executors.newFixedThreadPool(THREAD_POOL_SIZE);
        server.setExecutor(executor);

        // OOP: Lambda expressions as HttpHandler method references
        server.createContext("/api/auth/login", handlers::handleLogin);
        server.createContext("/api/auth/logout", handlers::handleLogout);
        server.createContext("/api/auth/me", handlers::handleMe);
        server.createContext("/api/dashboard", handlers::handleDashboard);
        server.createContext("/api/park", handlers::handlePark);
        server.createContext("/api/unpark", handlers::handleUnpark);
        server.createContext("/api/slots", handlers::handleSlots);
        server.createContext("/api/slots/status", handlers::handleSlotStatus);
        server.createContext("/api/floors", handlers::handleFloors);
        server.createContext("/api/vehicles/parked", handlers::handleParkedVehicles);
        server.createContext("/api/vehicles/search", handlers::handleSearchVehicles);
        server.createContext("/api/history", handlers::handleHistory);
        server.createContext("/api/pricing", handlers::handlePricing);
        server.createContext("/", handlers::handleStatic);

        server.start();
    }

    public void stop() {
        if (server != null) {
            server.stop(0);
        }
        if (executor != null) {
            executor.shutdownNow();
        }
    }
}
