package server.dao;

import common.entity.AuditLogEntry;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Data access for the audit_logs table.
 * Only this class runs SQL on audit_logs.
 */
public class AuditLogDao {

    private final Connection connection;

    public AuditLogDao(Connection connection) {
        this.connection = Objects.requireNonNull(connection);
    }

    /**
     * Inserts one entry inside the caller's open transaction (tx).
     * If the caller rolls back, this row is rolled back too, so the log
     * never records a change that did not really happen.
     */
    public void insert(Connection tx, AuditLogEntry entry) {
        String sql = "INSERT INTO audit_logs(timestamp, userId, action, entityType, entityId) "
                + "VALUES (?, ?, ?, ?, ?)";
        try (PreparedStatement p = tx.prepareStatement(sql)) {
            p.setObject(1, entry.getTimestamp());
            p.setInt(2, entry.getUserId());
            p.setString(3, entry.getAction());
            p.setString(4, entry.getEntityType());
            p.setInt(5, entry.getEntityId());
            p.executeUpdate();
        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
    }

    /**
     * Returns the newest entries first, at most `limit` rows.
     * synchronized: several client threads may share this connection.
     */
    public List<AuditLogEntry> findRecent(int limit) {
        String sql = "SELECT timestamp, userId, action, entityType, entityId "
                + "FROM audit_logs ORDER BY timestamp DESC LIMIT ?";
        synchronized (connection) {
            try (PreparedStatement p = connection.prepareStatement(sql)) {
                p.setInt(1, limit);
                List<AuditLogEntry> list = new ArrayList<>();
                try (ResultSet r = p.executeQuery()) {
                    while (r.next()) {
                        list.add(new AuditLogEntry(
                                r.getObject("timestamp", LocalDateTime.class),
                                r.getInt("userId"),
                                r.getString("action"),
                                r.getString("entityType"),
                                r.getInt("entityId")));
                    }
                }
                return list;
            } catch (SQLException e) {
                throw new IllegalStateException(e);
            }
        }
    }
}
