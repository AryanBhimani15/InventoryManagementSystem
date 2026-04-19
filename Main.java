import service.InventoryService;
import ui.ConsoleUI;
import ui.InventoryGUI;
import ui.WebServer;
import util.DBConnection;

/**
 * Main — Application Entry Point.
 *
 * This class starts the Inventory Management System.
 * It initializes the database connection, launches the UI,
 * and ensures the connection is properly closed on exit.
 *
 * HOW TO RUN:
 *  Console mode:  java -cp "out:lib/mysql-connector-j-8.3.0.jar" Main
 *  GUI mode:      java -cp "out:lib/mysql-connector-j-8.3.0.jar" Main --gui
 *  Web mode:      java -cp "out:lib/mysql-connector-j-8.3.0.jar" Main --web
 */
public class Main {

    public static void main(String[] args) {

        System.out.println("  [System] Starting Inventory Management System...");
        System.out.println(InventoryService.sha256Hex("admin123"));

        // Step 1: Establish database connection
        if (DBConnection.getConnection() == null) {
            System.err.println("  [System] Could not connect to database. Exiting.");
            return;
        }

        // Step 2: Check for mode flags
        boolean guiMode = false;
        boolean webMode = false;
        for (String arg : args) {
            if ("--gui".equalsIgnoreCase(arg)) guiMode = true;
            if ("--web".equalsIgnoreCase(arg)) webMode = true;
        }

        if (webMode) {
            // Step 3a: Start the embedded HTTP server
            System.out.println("  [System] Starting web server...");
            try {
                new WebServer().start();
                System.out.println("  Web app running at http://localhost:8080");
                // Block the main thread so the server keeps running
                Object lock = new Object();
                synchronized (lock) { lock.wait(); }
            } catch (Exception e) {
                System.err.println("  [System] Web server error: " + e.getMessage());
                DBConnection.closeConnection();
            }
        } else if (guiMode) {
            // Step 3b: Launch the Swing GUI
            System.out.println("  [System] Launching GUI mode...");
            InventoryGUI.launch();
            // GUI runs on the Event Dispatch Thread; main thread exits here.
            // DBConnection is left open for the lifetime of the GUI process.
        } else {
            // Step 3c: Launch the console UI (Presentation Layer)
            ConsoleUI ui = new ConsoleUI();
            ui.start();

            // Step 4: Close DB connection on exit
            DBConnection.closeConnection();
            System.out.println("  [System] Application terminated.");
        }
    }
}
