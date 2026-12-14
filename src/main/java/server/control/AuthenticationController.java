package server.control;

import common.entity.UserAccount;
import common.entity.UserRole;
import com.google.gson.JsonObject;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import java.io.Reader;
import java.io.IOException;
import java.sql.*;
import java.util.Objects;
import java.util.HexFormat;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.nio.charset.StandardCharsets;

public class AuthenticationController {

    private final Connection connection;

    public AuthenticationController(Connection connection) {

        this.connection = Objects.requireNonNull(connection);
    }

    public UserAccount authenticate(String username,
                                    String password) {

        if (username == null || username.isBlank()
                || password == null || password.isBlank()) {

            return null;
        }

        String sql = """
                SELECT id, username, passwordHash, role
                FROM user_accounts
                WHERE username = ?
                """;

        try (PreparedStatement p =
                     connection.prepareStatement(sql)) {

            p.setString(1, username);

            try (ResultSet r = p.executeQuery()) {

                if (!r.next()) {
                    return null;
                }

                String storedHash =
                        r.getString("passwordHash");

                if (!storedHash.equalsIgnoreCase(
                        sha256(password))) {

                    return null;
                }

                return new UserAccount(
                        r.getInt("id"),
                        r.getString("username"),
                        storedHash,
                        UserRole.valueOf(r.getString("role"))
                );
            }

        } catch (SQLException e) {

            throw new IllegalStateException(e);
        }
    }

    public boolean authorize(int userId, UserRole role) {

        if (userId <= 0 || role == null) {
            return false;
        }

        String sql = """
                SELECT role
                FROM user_accounts
                WHERE id = ?
                """;

        try (PreparedStatement p =
                     connection.prepareStatement(sql)) {

            p.setInt(1, userId);

            try (ResultSet r = p.executeQuery()) {

                return r.next()
                        && role.name().equals(
                        r.getString("role"));
            }

        } catch (SQLException e) {

            throw new IllegalStateException(e);
        }
    }

    public void manageAccount(int userId,
                              String username,
                              UserRole role) {

        if (userId <= 0 || username == null
                || username.isBlank() || role == null) {

            throw new IllegalArgumentException(
                    "Invalid account details");
        }

        String sql = """
                UPDATE user_accounts
                SET username = ?, role = ?
                WHERE id = ?
                """;

        try (PreparedStatement p =
                     connection.prepareStatement(sql)) {

            p.setString(1, username);
            p.setString(2, role.name());
            p.setInt(3, userId);

            if (p.executeUpdate() != 1) {

                throw new IllegalStateException(
                        "User account not found");
            }

        } catch (SQLException e) {

            throw new IllegalStateException(e);
        }
    }

    private static String sha256(String password) {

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
    public void loadInitialData(int userId, String path) {

        if (!authorize(userId, UserRole.Administrator)) {
            throw new SecurityException(
                    "Only administrators can load initial data");
        }

        if (path == null || path.isBlank()) {
            throw new IllegalArgumentException("Invalid file path");
        }

        try (Reader reader = Files.newBufferedReader(Path.of(path))) {

            JsonObject data = JsonParser.parseReader(reader)
                    .getAsJsonObject();

            boolean originalAutoCommit = connection.getAutoCommit();

            if (!originalAutoCommit) {
                throw new IllegalStateException(
                        "Another transaction is already active");
            }

            connection.setAutoCommit(false);

            try {

                loadUsers(data.getAsJsonArray("users"));

                loadEquipment(data.getAsJsonArray("equipment"));

                loadCrewMembers(data.getAsJsonArray("crewMembers"));

                connection.commit();

            } catch (SQLException | RuntimeException e) {

                connection.rollback();

                throw new IllegalStateException(
                        "Initial data loading failed", e);

            } finally {

                connection.setAutoCommit(originalAutoCommit);
            }

        } catch (IOException | SQLException e) {

            throw new IllegalStateException(
                    "Cannot load initial data", e);
        }
    }
    private void loadUsers(JsonArray users) throws SQLException {

        String sql = """
            INSERT INTO user_accounts
            (id, username, passwordHash, role)
            VALUES (?, ?, ?, ?)
            """;

        try (PreparedStatement p =
                     connection.prepareStatement(sql)) {

            for (JsonElement element : users) {

                JsonObject user = element.getAsJsonObject();

                p.setInt(1, user.get("id").getAsInt());

                p.setString(2,
                        user.get("username").getAsString());

                p.setString(3,
                        sha256(user.get("password").getAsString()));

                p.setString(4,
                        user.get("role").getAsString());

                p.executeUpdate();
            }
        }
    }
    private void loadEquipment(JsonArray equipment)
            throws SQLException {

        String sql = """
            INSERT INTO equipment
            (id, equipmentType, engineHours, hourlyRate)
            VALUES (?, ?, ?, ?)
            """;

        try (PreparedStatement p =
                     connection.prepareStatement(sql)) {

            for (JsonElement element : equipment) {

                JsonObject item = element.getAsJsonObject();

                insertResource(item);

                p.setInt(1, item.get("id").getAsInt());

                p.setString(2,
                        item.get("equipmentType").getAsString());

                p.setDouble(3,
                        item.get("engineHours").getAsDouble());

                p.setBigDecimal(4,
                        item.get("hourlyRate").getAsBigDecimal());

                p.executeUpdate();
            }
        }
    }
    private void loadCrewMembers(JsonArray crewMembers)
            throws SQLException {

        String sql = """
            INSERT INTO crew_members
            (id, fullName, crewRole, availability, hourlyRate)
            VALUES (?, ?, ?, ?, ?)
            """;

        try (PreparedStatement p =
                     connection.prepareStatement(sql)) {

            for (JsonElement element : crewMembers) {

                JsonObject member = element.getAsJsonObject();

                insertResource(member);

                p.setInt(1, member.get("id").getAsInt());

                p.setString(2,
                        member.get("fullName").getAsString());

                p.setString(3,
                        member.get("crewRole").getAsString());

                p.setString(4,
                        member.get("availability").getAsString());

                p.setBigDecimal(5,
                        member.get("hourlyRate").getAsBigDecimal());

                p.executeUpdate();
            }
        }
    }
    private void insertResource(JsonObject resource)
            throws SQLException {

        String sql = """
            INSERT INTO resources
            (id, currentStationId, status, version)
            VALUES (?, ?, ?, 0)
            """;

        try (PreparedStatement p =
                     connection.prepareStatement(sql)) {

            p.setInt(1, resource.get("id").getAsInt());

            p.setInt(2,
                    resource.get("currentStationId").getAsInt());

            p.setString(3,
                    resource.get("status").getAsString());

            p.executeUpdate();
        }
    }
}
