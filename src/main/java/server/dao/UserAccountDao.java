package server.dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

/** Table user_accounts of the schema crisissync_proto. */
public class UserAccountDao {

    private final Connection connection;

    public UserAccountDao(Connection connection) {
        this.connection = connection;
    }

    // Null if there is no such user.
    public String findPasswordHash(String username) throws SQLException {
        try (PreparedStatement p = connection.prepareStatement(
                "SELECT passwordHash FROM user_accounts WHERE username = ?")) {
            p.setString(1, username);
            try (ResultSet r = p.executeQuery()) {
                return r.next() ? r.getString("passwordHash") : null;
            }
        }
    }
}
