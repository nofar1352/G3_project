package server.control;

import server.dao.DatabaseConfig;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

/** Checks the MySQL connection before the server starts listening. */
public class DatabaseAccessController {

    private final String url;

    public DatabaseAccessController(String url) {
        this.url = url;
    }

    // Null when the connection works, otherwise the reason it failed.
    public String check() {
        try (Connection ignored = DriverManager.getConnection(
                url, DatabaseConfig.getUser(), DatabaseConfig.getPassword())) {
            return null;
        } catch (SQLException e) {
            return e.getMessage();
        }
    }

    // Kept only in the memory of this process.
    public void usePassword(String password) {
        System.setProperty("MYSQL_PASSWORD", password);
    }
}
