package server;

/**
 * MySQL connection settings for the server.
 *
 * Each value can be overridden without changing code, so every team member
 * (and the defense machine) can use their own MySQL password:
 *   1. Java system property, e.g. -DMYSQL_PASSWORD=...
 *   2. Environment variable,  e.g. $env:MYSQL_PASSWORD = ...
 *   3. Otherwise the default below.
 * Names: MYSQL_URL, MYSQL_USER, MYSQL_PASSWORD.
 */
public final class DatabaseConfig {

    private static final String DEFAULT_URL =
            "jdbc:mysql://localhost:3306/CrisisSync?serverTimezone=Asia/Jerusalem&useSSL=false&allowPublicKeyRetrieval=true";

    private static final String DEFAULT_USER = "root";

    private static final String DEFAULT_PASSWORD = "nofarofir12!";

    private DatabaseConfig() {
    }

    public static String getUrl() {
        return setting("MYSQL_URL", DEFAULT_URL);
    }

    public static String getUser() {
        return setting("MYSQL_USER", DEFAULT_USER);
    }

    public static String getPassword() {
        return setting("MYSQL_PASSWORD", DEFAULT_PASSWORD);
    }

    // System property first, then environment variable, then the default.
    private static String setting(String name, String defaultValue) {
        String value = System.getProperty(name);
        if (value == null || value.isBlank()) {
            value = System.getenv(name);
        }
        return (value == null || value.isBlank()) ? defaultValue : value;
    }
}
