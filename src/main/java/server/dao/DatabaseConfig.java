package server.dao;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

/**
 * MySQL connection settings for the server.
 *
 * Each value can be overridden without changing code, so every team member
 * (and the defense machine) can use their own MySQL password:
 *   1. Java system property, e.g. -DMYSQL_PASSWORD=...
 *   2. Environment variable,  e.g. $env:MYSQL_PASSWORD = ...
 *   3. The file .env in the working folder (never in Git, see .env.example).
 *   4. Otherwise the default below. There is no default password:
 *      the server application asks for it when it starts.
 * Names: MYSQL_URL, MYSQL_USER, MYSQL_PASSWORD.
 */
public final class DatabaseConfig {

    private static final String DEFAULT_URL =
            "jdbc:mysql://localhost:3306/crisissync_proto?serverTimezone=Asia/Jerusalem&useSSL=false&allowPublicKeyRetrieval=true";

    private static final String DEFAULT_USER = "root";

    private static final Map<String, String> LOCAL = loadEnvFile();

    private DatabaseConfig() {
    }

    public static String getUrl() {
        return setting("MYSQL_URL", DEFAULT_URL);
    }

    public static String getUser() {
        return setting("MYSQL_USER", DEFAULT_USER);
    }

    public static String getPassword() {
        return setting("MYSQL_PASSWORD", "");
    }

    // Lines of NAME=value. Everything after the first '=' is the value, so a password may contain any character.
    private static Map<String, String> loadEnvFile() {
        Map<String, String> values = new HashMap<>();
        Path file = Path.of(".env");
        if (Files.exists(file)) {
            try {
                for (String line : Files.readAllLines(file)) {
                    int equals = line.indexOf('=');
                    if (equals > 0 && !line.startsWith("#")) {
                        values.put(line.substring(0, equals).trim(), line.substring(equals + 1).trim());
                    }
                }
            } catch (IOException e) {
                throw new IllegalStateException("Cannot read " + file, e);
            }
        }
        return values;
    }

    // System property first, then environment variable, then .env, then the default.
    private static String setting(String name, String defaultValue) {
        String value = System.getProperty(name);
        if (value == null || value.isBlank()) {
            value = System.getenv(name);
        }
        if (value == null || value.isBlank()) {
            value = LOCAL.get(name);
        }
        return (value == null || value.isBlank()) ? defaultValue : value;
    }
}
