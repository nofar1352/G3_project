package server.dao;

import common.entity.Event;
import common.entity.EventType;
import common.entity.EventStatus;
import java.math.BigDecimal;

import java.sql.*;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public class EventDao {

    private final Connection connection;

    public EventDao(Connection connection) {
        this.connection = Objects.requireNonNull(connection);
    }

    public List<Event> findMonthlyEvents(YearMonth month) {

        List<Event> events = new ArrayList<>();

        String sql = "SELECT * FROM events "
                + "WHERE openedAt >= ? AND openedAt < ? "
                + "ORDER BY openedAt";

        try (PreparedStatement p =
                     connection.prepareStatement(sql)) {

            p.setObject(1, month.atDay(1).atStartOfDay());

            p.setObject(2, month.plusMonths(1)
                    .atDay(1).atStartOfDay());

            try (ResultSet r = p.executeQuery()) {

                while (r.next()) {

                    Event event = new Event(
                            r.getInt("id"),
                            r.getString("name"),
                            EventType.valueOf(r.getString("type")),
                            r.getString("location"),
                            r.getObject("openedAt", LocalDateTime.class),
                            r.getObject("closedAt", LocalDateTime.class),
                            r.getObject("cancelledAt", LocalDateTime.class),
                            EventStatus.valueOf(r.getString("status"))
                    );

                    events.add(event);
                }
            }

            return events;

        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
    }

    public String getStatus(int eventId) {

        String sql = "SELECT status FROM events WHERE id=?";

        try (PreparedStatement p =
                     connection.prepareStatement(sql)) {

            p.setInt(1, eventId);

            try (ResultSet r = p.executeQuery()) {

                if (r.next()) {
                    return r.getString("status");
                }

                throw new IllegalStateException(
                        "Event not found: " + eventId);
            }

        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
    }

    public void save(Event event) {

        String sql = "INSERT INTO events "
                + "(id, name, type, location, openedAt, "
                + "closedAt, cancelledAt, status) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?) "
                + "ON DUPLICATE KEY UPDATE "
                + "name=?, type=?, location=?, openedAt=?, "
                + "closedAt=?, cancelledAt=?, status=?";

        try (PreparedStatement p =
                     connection.prepareStatement(sql)) {

            p.setInt(1, event.getId());
            p.setString(2, event.getName());
            p.setString(3, event.getType().name());
            p.setString(4, event.getLocation());
            p.setObject(5, event.getOpenedAt());
            p.setObject(6, event.getClosedAt());
            p.setObject(7, event.getCancelledAt());
            p.setString(8, event.getStatus().name());

            p.setString(9, event.getName());
            p.setString(10, event.getType().name());
            p.setString(11, event.getLocation());
            p.setObject(12, event.getOpenedAt());
            p.setObject(13, event.getClosedAt());
            p.setObject(14, event.getCancelledAt());
            p.setString(15, event.getStatus().name());

            p.executeUpdate();

        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
    }
    public BigDecimal calculateCosts(int eventId) {

        String sql = """
            SELECT
                COUNT(*) AS total,
                COUNT(CASE
                    WHEN endedAt IS NULL
                    OR usageHours IS NULL
                    OR hourlyRate IS NULL
                    OR consumableCost IS NULL
                    OR usageHours < 0
                    OR hourlyRate < 0
                    OR consumableCost < 0
                    THEN 1
                END) AS incomplete,
                SUM(usageHours * hourlyRate
                    + consumableCost) AS totalCost
            FROM resource_usage ru
            JOIN tasks t ON t.id = ru.taskId
            WHERE t.eventId = ?
            """;

        try (PreparedStatement p =
                     connection.prepareStatement(sql)) {

            p.setInt(1, eventId);

            try (ResultSet r = p.executeQuery()) {

                r.next();

                if (r.getInt("total") == 0
                        || r.getInt("incomplete") > 0) {

                    throw new IllegalStateException(
                            "Event cost data is missing");
                }

                return r.getBigDecimal("totalCost");
            }

        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
    }
    public void saveSettlement(int eventId,
                               BigDecimal totalCost,
                               String transactionToken) {

        String sql = """
            INSERT INTO settlements
            (eventId, totalCost, transactionToken)
            VALUES (?, ?, ?)
            """;

        try (PreparedStatement p =
                     connection.prepareStatement(sql)) {

            p.setInt(1, eventId);
            p.setBigDecimal(2, totalCost);
            p.setString(3, transactionToken);

            p.executeUpdate();

        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
    }
    public Event findById(int eventId) {

        String sql = "SELECT * FROM events "
                + "WHERE id = ? FOR UPDATE";

        try (PreparedStatement p =
                     connection.prepareStatement(sql)) {

            p.setInt(1, eventId);

            try (ResultSet r = p.executeQuery()) {

                if (!r.next()) {
                    throw new IllegalStateException(
                            "Event not found: " + eventId);
                }

                return new Event(
                        r.getInt("id"),
                        r.getString("name"),
                        EventType.valueOf(r.getString("type")),
                        r.getString("location"),
                        r.getObject("openedAt", LocalDateTime.class),
                        r.getObject("closedAt", LocalDateTime.class),
                        r.getObject("cancelledAt", LocalDateTime.class),
                        EventStatus.valueOf(r.getString("status"))
                );
            }

        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
    }
    public boolean allTasksFinal(int eventId) {

        String sql = "SELECT status FROM tasks "
                + "WHERE eventId = ? FOR UPDATE";

        try (PreparedStatement p =
                     connection.prepareStatement(sql)) {

            p.setInt(1, eventId);

            try (ResultSet r = p.executeQuery()) {

                while (r.next()) {

                    String status = r.getString("status");

                    if (!"Completed".equals(status)
                            && !"Cancelled".equals(status)) {

                        return false;
                    }
                }

                return true;
            }

        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
    }
    public Event insert(Event event) {

        String sql = """
            INSERT INTO events
            (name, type, location, openedAt, status)
            VALUES (?, ?, ?, ?, ?)
            """;

        try (PreparedStatement p =
                     connection.prepareStatement(
                             sql, Statement.RETURN_GENERATED_KEYS)) {

            p.setString(1, event.getName());
            p.setString(2, event.getType().name());
            p.setString(3, event.getLocation());
            p.setObject(4, event.getOpenedAt());
            p.setString(5, event.getStatus().name());

            p.executeUpdate();

            try (ResultSet keys = p.getGeneratedKeys()) {

                if (keys.next()) {

                    return new Event(
                            keys.getInt(1),
                            event.getName(),
                            event.getType(),
                            event.getLocation(),
                            event.getOpenedAt(),
                            null,
                            null,
                            event.getStatus()
                    );
                }

                throw new IllegalStateException(
                        "Event ID was not generated");
            }

        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
    }
    public String getTaskDetails(int eventId) {

        String sql = """
            SELECT t.id, t.name, t.status,
                   t.estimatedDuration,
                   t.startedAt, t.completedAt,
                   tr.resourceId,
                   e.equipmentType,
                   c.fullName,
                   c.crewRole
            FROM tasks t
            LEFT JOIN task_resources tr
                ON t.id = tr.taskId
            LEFT JOIN equipment e
                ON tr.resourceId = e.id
            LEFT JOIN crew_members c
                ON tr.resourceId = c.id
            WHERE t.eventId = ?
            ORDER BY t.id, tr.resourceId
            """;

        StringBuilder details = new StringBuilder();

        try (PreparedStatement p =
                     connection.prepareStatement(sql)) {

            p.setInt(1, eventId);

            try (ResultSet rs = p.executeQuery()) {

                int previousTaskId = -1;

                while (rs.next()) {

                    int taskId = rs.getInt("id");

                    if (taskId != previousTaskId) {

                        details.append("\nTask ")
                                .append(taskId)
                                .append(": ")
                                .append(rs.getString("name"))
                                .append("\nStatus: ")
                                .append(rs.getString("status"))
                                .append("\n");
                        long estimatedDuration =
                                rs.getLong("estimatedDuration");

                        java.sql.Timestamp startedAt =
                                rs.getTimestamp("startedAt");

                        java.sql.Timestamp completedAt =
                                rs.getTimestamp("completedAt");

                        if (startedAt != null
                                && ("Active".equals(rs.getString("status"))
                                || "Completed".equals(rs.getString("status")))) {

                            java.time.LocalDateTime end = completedAt != null
                                    ? completedAt.toLocalDateTime()
                                    : java.time.LocalDateTime.now();

                            long elapsed = java.time.Duration.between(
                                    startedAt.toLocalDateTime(),
                                    end
                            ).getSeconds();

                            if (elapsed > estimatedDuration) {

                                details.append("Time exceeded: ")
                                        .append(elapsed - estimatedDuration)
                                        .append(" seconds\n");
                            }
                        }

                        previousTaskId = taskId;
                    }

                    if (rs.getObject("resourceId") != null) {

                        details.append("  Resource: ")
                                .append(rs.getInt("resourceId"));

                        if (rs.getString("equipmentType") != null) {

                            details.append(" - ")
                                    .append(rs.getString("equipmentType"));

                        } else if (rs.getString("fullName") != null) {

                            details.append(" - ")
                                    .append(rs.getString("fullName"))
                                    .append(" (")
                                    .append(rs.getString("crewRole"))
                                    .append(")");
                        }

                        details.append("\n");
                    }
                }
            }

            return details.toString();

        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
    }
    public String getTaskDependencies(int eventId) {

        String sql = """
            SELECT d.predecessorTaskId,
                   d.successorTaskId
            FROM task_dependencies d
            JOIN tasks t
                ON t.id = d.successorTaskId
            WHERE t.eventId = ?
            ORDER BY d.predecessorTaskId,
                     d.successorTaskId
            """;

        StringBuilder dependencies = new StringBuilder();

        try (PreparedStatement p =
                     connection.prepareStatement(sql)) {

            p.setInt(1, eventId);

            try (ResultSet rs = p.executeQuery()) {

                while (rs.next()) {

                    dependencies.append("Task ")
                            .append(rs.getInt("predecessorTaskId"))
                            .append(" -> Task ")
                            .append(rs.getInt("successorTaskId"))
                            .append("\n");
                }
            }

            return dependencies.toString();

        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
    }
    public double getProgress(int eventId) {

        String sql = """
            SELECT COUNT(*) AS total,
                   SUM(CASE WHEN status = 'Completed'
                       THEN 1 ELSE 0 END) AS completed
            FROM tasks
            WHERE eventId = ?
            """;

        try (PreparedStatement p =
                     connection.prepareStatement(sql)) {

            p.setInt(1, eventId);

            try (ResultSet rs = p.executeQuery()) {

                if (rs.next()) {

                    int total = rs.getInt("total");
                    int completed = rs.getInt("completed");

                    return total == 0
                            ? 0
                            : completed * 100.0 / total;
                }
            }

            return 0;

        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
    }
    public List<Integer> findEventsByCommander(int commanderId) {

        String sql = """
            SELECT DISTINCT t.eventId
            FROM tasks t
            JOIN task_resources tr
                ON t.id = tr.taskId
            JOIN crew_members c
                ON tr.resourceId = c.id
            WHERE c.id = ?
            AND c.crewRole = 'FieldCommander'
            ORDER BY t.eventId
            """;

        List<Integer> eventIds = new ArrayList<>();

        try (PreparedStatement p =
                     connection.prepareStatement(sql)) {

            p.setInt(1, commanderId);

            try (ResultSet rs = p.executeQuery()) {

                while (rs.next()) {
                    eventIds.add(rs.getInt("eventId"));
                }
            }

            return eventIds;

        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
    }

}