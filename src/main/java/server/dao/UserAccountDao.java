package server.dao;

import common.entity.*;
import java.sql.*;
import java.util.ArrayList;

public class UserAccountDao {

    private final Connection db;

    public UserAccountDao(Connection db) {
        this.db = db;
    }

    public UserAccount findByUsername(String username) throws SQLException {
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
        }
    }

    public ArrayList<common.protocol.Messages.AccountSummary> findAll() throws SQLException {
        var result = new ArrayList<common.protocol.Messages.AccountSummary>();

        try (var p = db.prepareStatement(
                "SELECT id,username,role FROM user_accounts ORDER BY id");
             var r = p.executeQuery()) {

            while (r.next()) {
                result.add(new common.protocol.Messages.AccountSummary(
                        r.getInt(1),
                        r.getString(2),
                        UserRole.valueOf(r.getString(3))));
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
}