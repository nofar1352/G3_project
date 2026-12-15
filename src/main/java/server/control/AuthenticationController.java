package server.control;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import common.entity.UserAccount;
import common.entity.UserRole;
import server.dao.AuditLogDao;
import server.dao.ResourceDao;
import server.dao.UserAccountDao;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.HexFormat;
import java.util.Objects;

/**
 * Login, role checks, account management and initial data loading.
 * All SQL is in UserAccountDao and ResourceDao.
 */
public class AuthenticationController {

    private final Connection connection;
    private final UserAccountDao userAccountDao;
    private final ResourceDao resourceDao;

    public AuthenticationController(Connection connection) {

        this.connection = Objects.requireNonNull(connection);
        this.userAccountDao = new UserAccountDao(connection);
        this.resourceDao = new ResourceDao(connection);
    }

    // Returns the account, or null when the username or password is wrong.
    public UserAccount authenticate(String username,
                                    String password) {

        if (username == null || username.isBlank()
                || password == null || password.isBlank()) {

            return null;
        }

        UserAccount user = userAccountDao.findByUsername(username);

        if (user == null || !user.getPasswordHash()
                .equalsIgnoreCase(sha256(password))) {

            return null;
        }

        return user;
    }

    public boolean authorize(int userId, UserRole role) {

        return userId > 0 && role != null
                && role == userAccountDao.findRole(userId);
    }

    public void manageAccount(int userId,
                              String username,
                              UserRole role) {

        if (userId <= 0 || username == null
                || username.isBlank() || role == null) {

            throw new IllegalArgumentException(
                    "Invalid account details");
        }

        if (!userAccountDao.updateAccount(userId, username, role)) {

            throw new IllegalStateException(
                    "User account not found");
        }
    }

    // Loads users, equipment and crew members from a JSON file: all or nothing.
    public void loadInitialData(int userId, String path) {

        if (!authorize(userId, UserRole.Administrator)) {
            throw new SecurityException(
                    "Only administrators can load initial data");
        }

        if (path == null || path.isBlank()) {
            throw new IllegalArgumentException("Invalid file path");
        }

        String json;
        try {
            json = Files.readString(Path.of(path));
        } catch (IOException e) {
            throw new IllegalStateException("Cannot read initial data file", e);
        }
        loadInitialDataJson(userId, json);
    }

    // Same, when the file was read on the administrator's computer.
    public void loadInitialDataJson(int userId, String json) {

        if (!authorize(userId, UserRole.Administrator)) {
            throw new SecurityException(
                    "Only administrators can load initial data");
        }

        JsonObject data;
        try {
            data = JsonParser.parseString(json).getAsJsonObject();
        } catch (RuntimeException e) {
            throw new IllegalArgumentException("The file is not a valid JSON data file", e);
        }

        try {

            if (!connection.getAutoCommit()) {
                throw new IllegalStateException(
                        "Another transaction is already active");
            }

            connection.setAutoCommit(false);

            try {

                loadUsers(data.getAsJsonArray("users"));

                loadEquipment(data.getAsJsonArray("equipment"));

                loadCrewMembers(data.getAsJsonArray("crewMembers"));
                linkUsers(data.getAsJsonArray("users"));
                new AuditController(new AuditLogDao(connection), user -> false)
                        .record(connection, userId, AuditController.LOAD_INITIAL_DATA,
                                AuditController.ACCOUNT, userId);

                connection.commit();

            } catch (SQLException | RuntimeException e) {

                connection.rollback();

                throw new IllegalStateException(
                        "Initial data loading failed, nothing was saved: " + rootMessage(e), e);

            } finally {

                connection.setAutoCommit(true);
            }

        } catch (SQLException e) {

            throw new IllegalStateException(
                    "Cannot load initial data", e);
        }
    }

    private void loadUsers(JsonArray users) {

        for (JsonElement element : users) {

            JsonObject user = element.getAsJsonObject();

            userAccountDao.insert(
                    user.get("id").getAsInt(),
                    user.get("username").getAsString(),
                    sha256(user.get("password").getAsString()),
                    user.get("role").getAsString());
        }
    }

    private void loadEquipment(JsonArray equipment) {

        for (JsonElement element : equipment) {

            JsonObject item = element.getAsJsonObject();

            insertResource(item);

            resourceDao.insertEquipment(
                    item.get("id").getAsInt(),
                    item.get("equipmentType").getAsString(),
                    item.get("engineHours").getAsDouble(),
                    item.get("hourlyRate").getAsBigDecimal());
        }
    }

    private void loadCrewMembers(JsonArray crewMembers) {

        for (JsonElement element : crewMembers) {

            JsonObject member = element.getAsJsonObject();

            insertResource(member);

            resourceDao.insertCrewMember(
                    member.get("id").getAsInt(),
                    member.get("fullName").getAsString(),
                    member.get("crewRole").getAsString(),
                    member.get("availability").getAsString(),
                    member.get("hourlyRate").getAsBigDecimal());
        }
    }

    private void insertResource(JsonObject resource) {

        resourceDao.insertResource(
                resource.get("id").getAsInt(),
                resource.get("currentStationId").getAsInt(),
                resource.get("status").getAsString());
    }

    // Optional "crewMemberId" of a user. Runs after the crew members exist.
    private void linkUsers(JsonArray users) {
        for (JsonElement element : users) {
            JsonObject user = element.getAsJsonObject();
            if (user.has("crewMemberId")) {
                userAccountDao.updateDetails(
                        user.get("id").getAsInt(),
                        user.get("username").getAsString(),
                        null,
                        UserRole.valueOf(user.get("role").getAsString()),
                        user.get("crewMemberId").getAsInt());
            }
        }
    }

    private static String rootMessage(Throwable error) {
        Throwable cause = error;
        while (cause.getCause() != null) {
            cause = cause.getCause();
        }
        return cause.getMessage();
    }

    static String sha256(String password) {

        try {

            byte[] hash = MessageDigest
                    .getInstance("SHA-256")
                    .digest(password.getBytes(
                            StandardCharsets.UTF_8));

            return HexFormat.of().formatHex(hash);

        } catch (NoSuchAlgorithmException e) {

            throw new IllegalStateException(e);
        }
    }
}
