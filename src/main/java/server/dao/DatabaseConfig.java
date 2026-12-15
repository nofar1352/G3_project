package server.dao;

import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/**
 * MySQL connection settings for the server.
 *
 * Each value can be overridden without changing code, so every team member
 * (and the defense machine) can use their own MySQL password:
 *   1. Java system property, e.g. -DMYSQL_PASSWORD=...
 *   2. Environment variable,  e.g. $env:MYSQL_PASSWORD = ...
 *   3. The file database-local.properties in the working folder (never in Git).
 *   4. Otherwise the default below. There is no default password:
 *      the server application asks for it when it starts.
 * Names: MYSQL_URL, MYSQL_PROTO_URL, MYSQL_USER, MYSQL_PASSWORD.
 */
public final class DatabaseConfig {

    private static final String DEFAULT_URL =
            "jdbc:mysql://localhost:3306/CrisisSync?serverTimezone=Asia/Jerusalem&useSSL=false&allowPublicKeyRetrieval=true";

    private static final String DEFAULT_USER = "root";

    // The separate schema of the Assignment 2 prototype.
    private static final String DEFAULT_PROTO_URL =
            DEFAULT_URL.replace("/CrisisSync?", "/crisissync_proto?");

    private static final Properties LOCAL = loadLocalFile();

    private DatabaseConfig() {
    }

    public static String getUrl() {
        return setting("MYSQL_URL", DEFAULT_URL);
    }

    public static String getPrototypeUrl() {
        return setting("MYSQL_PROTO_URL", DEFAULT_PROTO_URL);
    }

    public static String getUser() {
        return setting("MYSQL_USER", DEFAULT_USER);
    }

    public static String getPassword() {
        return setting("MYSQL_PASSWORD", "");
    }

    private static Properties loadLocalFile() {
        Properties properties = new Properties();
        Path file = Path.of("database-local.properties");
        if (Files.exists(file)) {
            try (Reader reader = Files.newBufferedReader(file)) {
                properties.load(reader);
            } catch (IOException e) {
                throw new IllegalStateException("Cannot read " + file, e);
            }
        }
        return properties;
    }

    // System property first, then environment variable, then the local file, then the default.
    private static String setting(String name, String defaultValue) {
        String value = System.getProperty(name);
        if (value == null || value.isBlank()) {
            value = System.getenv(name);
        }
        if (value == null || value.isBlank()) {
            value = LOCAL.getProperty(name);
        }
        return (value == null || value.isBlank()) ? defaultValue : value;
    }
}
