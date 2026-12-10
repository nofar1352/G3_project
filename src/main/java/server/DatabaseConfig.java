package server;

public final class DatabaseConfig {

    private static final String DEFAULT_URL =
            "jdbc:mysql://localhost:3306/CrisisSync?serverTimezone=Asia/Jerusalem&useSSL=false&allowPublicKeyRetrieval=true";

    private static final String DEFAULT_USER = "root";

    private static final String DEFAULT_PASSWORD = "nofarofir12!";

    private DatabaseConfig() {
    }

    public static String getUrl() {
        return DEFAULT_URL;
    }

    public static String getUser() {
        return DEFAULT_USER;
    }

    public static String getPassword() {
        return DEFAULT_PASSWORD;
    }
}