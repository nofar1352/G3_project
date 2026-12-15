package server.dao;

import common.entity.*;
import java.sql.*;
import java.util.ArrayList;

public class UserAccountDao {

    private final Connection db;

    public UserAccountDao(Connection db) {
        this.db = db;
    }

    public UserAccount findByUsername(String username) {
        try (var p = db.prepareStatement(
                "SELECT id,username,passwordHash,role FROM user_accounts WHERE username=?")) {
            p.setString(1, username);

            try (var r = p.executeQuery()) {
                return r.next()
                        ? new UserAccount(
                        r.getInt(1),
                        r.getString(2),
                        r.getString(3),
                        UserRole.valueOf(r.getString(4)))
                        : null;
            }
        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
    }

    // The role of a user, or null if there is no such user.
    public UserRole findRole(int userId) {
        try (var p = db.prepareStatement(
                "SELECT role FROM user_accounts WHERE id=?")) {
            p.setInt(1, userId);

            try (var r = p.executeQuery()) {
                return r.next() ? UserRole.valueOf(r.getString(1)) : null;
            }
        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
    }

    // False if there is no such user.
    public boolean updateAccount(int userId, String username, UserRole role) {
        try (var p = db.prepareStatement(
                "UPDATE user_accounts SET username=?, role=? WHERE id=?")) {
            p.setString(1, username);
            p.setString(2, role.name());
            p.setInt(3, userId);
            return p.executeUpdate() == 1;
        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
    }

    public void insert(int id, String username, String passwordHash, String role) {
        try (var p = db.prepareStatement(
                "INSERT INTO user_accounts (id, username, passwordHash, role) VALUES (?, ?, ?, ?)")) {
            p.setInt(1, id);
            p.setString(2, username);
            p.setString(3, passwordHash);
            p.setString(4, role);
            p.executeUpdate();
        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
    }

    public ArrayList<common.protocol.Messages.AccountSummary> findAll() throws SQLException {
        var result = new ArrayList<common.protocol.Messages.AccountSummary>();

        try (var p = db.prepareStatement(
                "SELECT id,username,role,crewMemberId FROM user_accounts ORDER BY id");
             var r = p.executeQuery()) {

            while (r.next()) {
                result.add(new common.protocol.Messages.AccountSummary(
                        r.getInt(1),
                        r.getString(2),
                        UserRole.valueOf(r.getString(3)),
                        r.getObject(4, Integer.class)));
            }
        }

        return result;
    }

    public Integer findCrewMemberId(int userId) {

        String sql = """
                SELECT crewMemberId
                FROM user_accounts
                WHERE id = ?
                """;

        try (PreparedStatement p = db.prepareStatement(sql)) {

            p.setInt(1, userId);

            try (ResultSet rs = p.executeQuery()) {

                return rs.next()
                        ? rs.getObject("crewMemberId", Integer.class)
                        : null;
            }

        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
    }

    // The last row is locked, so two administrators never get the same id.
    public int nextId() {
        try (var p = db.prepareStatement(
                "SELECT id FROM user_accounts ORDER BY id DESC LIMIT 1 FOR UPDATE");
             var r = p.executeQuery()) {
            return r.next() ? r.getInt(1) + 1 : 1;
        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
    }

    // passwordHash null: keep the current password. False if there is no such user.
    public boolean updateDetails(int userId, String username, String passwordHash,
                                 UserRole role, Integer crewMemberId) {
        try (var p = db.prepareStatement(
                "UPDATE user_accounts SET username=?, passwordHash=COALESCE(?, passwordHash), "
                        + "role=?, crewMemberId=? WHERE id=?")) {
            p.setString(1, username);
            p.setString(2, passwordHash);
            p.setString(3, role.name());
            p.setObject(4, crewMemberId);
            p.setInt(5, userId);
            return p.executeUpdate() == 1;
        } catch (SQLIntegrityConstraintViolationException e) {
            throw new IllegalArgumentException(
                    "The username is taken, or the crew member does not exist or already has an account", e);
        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
    }
}
