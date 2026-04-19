package util;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

/**
 * DBConnection — Utility class for managing JDBC database connections.
 *
 * Uses the Singleton-like pattern: provides a single point of connection.
 * Update DB_URL, DB_USER, and DB_PASSWORD to match your MySQL setup.
 */
public class DBConnection {

    // ─── Database Configuration ───────────────────────────────────────────────
    // Read from environment variables so credentials never live in source.
    // See .env.example for the expected keys.
    private static final String DB_URL      = envOr("DB_URL",      "jdbc:mysql://localhost:3306/inventory_db");
    private static final String DB_USER     = envOr("DB_USER",     "root");
    private static final String DB_PASSWORD = envOr("DB_PASSWORD", "");

    private static String envOr(String key, String fallback) {
        String v = System.getenv(key);
        return (v == null || v.isEmpty()) ? fallback : v;
    }

    // Static Connection object (shared across calls)
    private static Connection connection = null;

    /**
     * Returns an active database connection.
     * Creates a new one if none exists or the existing one is closed.
     *
     * @return Connection object
     */
    public static Connection getConnection() {
        try {
            // Load the MySQL JDBC Driver (not needed for JDBC 4.0+, but good practice)
            Class.forName("com.mysql.cj.jdbc.Driver");

            // Create connection if it doesn't exist
            if (connection == null || connection.isClosed()) {
                connection = DriverManager.getConnection(DB_URL, DB_USER, DB_PASSWORD);
                System.out.println("[DB] Connection established successfully.");
            }
        } catch (ClassNotFoundException e) {
            System.err.println("[DB ERROR] MySQL JDBC Driver not found: " + e.getMessage());
        } catch (SQLException e) {
            System.err.println("[DB ERROR] Failed to connect: " + e.getMessage());
        }
        return connection;
    }

    /**
     * Closes the database connection.
     * Call this when the application exits.
     */
    public static void closeConnection() {
        try {
            if (connection != null && !connection.isClosed()) {
                connection.close();
                System.out.println("[DB] Connection closed.");
            }
        } catch (SQLException e) {
            System.err.println("[DB ERROR] Failed to close connection: " + e.getMessage());
        }
    }
}
