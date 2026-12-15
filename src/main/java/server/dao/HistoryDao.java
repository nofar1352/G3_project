package server.dao;

import common.entity.EventStatus;
import common.entity.EventType;
import common.protocol.Messages.EventFilter;
import common.protocol.Messages.EventSummary;

import java.sql.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** Read-only queries for the event list and the full history of one event. */
public class HistoryDao {

    private static final String EVENT_COLUMNS =
            "SELECT id, name, type, location, openedAt, COALESCE(closedAt, cancelledAt) AS endedAt, status FROM events ";

    private final Connection connection;

    public HistoryDao(Connection connection) {
        this.connection = Objects.requireNonNull(connection);
    }

    // Newest first. A null field in the filter means "any".
    public List<EventSummary> findEvents(EventFilter filter) {
        StringBuilder sql = new StringBuilder(EVENT_COLUMNS + "WHERE 1=1");
        List<Object> values = new ArrayList<>();
        if (filter.from() != null) {
            sql.append(" AND openedAt >= ?");
            values.add(filter.from().atStartOfDay());
        }
        if (filter.to() != null) {
            sql.append(" AND openedAt < ?");
            values.add(filter.to().plusDays(1).atStartOfDay());
        }
        if (filter.type() != null) {
            sql.append(" AND type = ?");
            values.add(filter.type().name());
        }
        if (filter.status() != null) {
            sql.append(" AND status = ?");
            values.add(filter.status().name());
        }
        sql.append(" ORDER BY openedAt DESC, id DESC");
        return query(sql.toString(), HistoryDao::readEvent, values.toArray());
    }

    public EventSummary findEvent(int eventId) {
        List<EventSummary> found = query(EVENT_COLUMNS + "WHERE id = ?", HistoryDao::readEvent, eventId);
        return found.isEmpty() ? null : found.getFirst();
    }

    // One line per task, with every resource that was ever reserved for it.
    public List<String> findTasks(int eventId) {
        return query("""
                SELECT t.id, t.name, t.status,
                       GROUP_CONCAT(DISTINCT CONCAT(ru.resourceId, ' ', COALESCE(e.equipmentType, c.fullName))
                                    ORDER BY ru.resourceId SEPARATOR ', ') AS resources
                FROM tasks t
                LEFT JOIN resource_usage ru ON ru.taskId = t.id
                LEFT JOIN equipment e ON e.id = ru.resourceId
                LEFT JOIN crew_members c ON c.id = ru.resourceId
                WHERE t.eventId = ?
                GROUP BY t.id, t.name, t.status
                ORDER BY t.id
                """,
                r -> "Task " + r.getInt("id") + ": " + r.getString("name") + " [" + r.getString("status") + "]"
                        + (r.getString("resources") == null ? "" : " - " + r.getString("resources")),
                eventId);
    }

    // Null when the event was not settled.
    public String findSettlement(int eventId) {
        List<String> found = query(
                "SELECT totalCost, transactionToken, settledAt FROM settlements WHERE eventId = ?",
                r -> "Cost " + r.getBigDecimal("totalCost") + ", transaction " + r.getString("transactionToken")
                        + ", " + r.getObject("settledAt", LocalDateTime.class).withNano(0),
                eventId);
        return found.isEmpty() ? null : found.getFirst();
    }

    // Oldest first: every recorded action on the event and on its tasks.
    public List<String> findTimeline(int eventId) {
        return query("""
                SELECT a.timestamp, u.username, a.action, a.entityType, a.entityId
                FROM audit_logs a
                LEFT JOIN user_accounts u ON u.id = a.userId
                WHERE (a.entityType = 'Event' AND a.entityId = ?)
                   OR (a.entityType = 'Task' AND a.entityId IN (SELECT id FROM tasks WHERE eventId = ?))
                ORDER BY a.timestamp
                """,
                r -> r.getObject("timestamp", LocalDateTime.class).withNano(0) + " | " + r.getString("username")
                        + " | " + r.getString("action") + " | " + r.getString("entityType") + " " + r.getInt("entityId"),
                eventId, eventId);
    }

    private static EventSummary readEvent(ResultSet r) throws SQLException {
        return new EventSummary(
                r.getInt("id"),
                r.getString("name"),
                EventType.valueOf(r.getString("type")),
                r.getString("location"),
                r.getObject("openedAt", LocalDateTime.class),
                r.getObject("endedAt", LocalDateTime.class),
                EventStatus.valueOf(r.getString("status")));
    }

    private interface RowReader<T> {
        T read(ResultSet r) throws SQLException;
    }

    private <T> List<T> query(String sql, RowReader<T> reader, Object... values) {
        try (PreparedStatement p = connection.prepareStatement(sql)) {
            for (int i = 0; i < values.length; i++) {
                p.setObject(i + 1, values[i]);
            }
            List<T> rows = new ArrayList<>();
            try (ResultSet r = p.executeQuery()) {
                while (r.next()) {
                    rows.add(reader.read(r));
                }
            }
            return rows;
        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
    }
}
