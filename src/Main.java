import java.io.IOException;
import server.ParkingHttpServer;
import service.ParkingLotManager;

/**
 * Application entry point for the Core Java Parking Lot Management System.
 */
public class Main {

    public static void main(String[] args) {
        int port = ParkingHttpServer.DEFAULT_PORT;
        if (args.length > 0) {
            try {
                port = Integer.parseInt(args[0]);
            } catch (NumberFormatException ex) {
                System.err.println("Invalid port argument '" + args[0] + "'. Using default port " + port);
            }
        }

        // Initialize Singleton manager (loads CSV data or seeds 2 floors / 20 slots)
        ParkingLotManager manager = ParkingLotManager.getInstance();
        ParkingHttpServer server = new ParkingHttpServer(port);

        try {
            server.start();
            System.out.println("====================================================");
            System.out.println("  " + ParkingLotManager.PARKING_LOT_NAME);
            System.out.println("  Server running at: http://localhost:" + port);
            System.out.println("  Summary: " + manager.toReportString());
            System.out.println("  Demo Admin     : admin / admin123");
            System.out.println("  Demo Attendant : attendant / att123");
            System.out.println("====================================================");
        } catch (IOException ex) {
            System.err.println("Failed to start HTTP server on port " + port + ": " + ex.getMessage());
            System.exit(1);
        }
    }
}
