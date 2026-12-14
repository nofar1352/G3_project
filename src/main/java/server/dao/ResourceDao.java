package server.dao;

import common.entity.*;

import java.sql.*;
import java.util.*;
import java.time.LocalDateTime;

public class ResourceDao {

    private final Connection connection;

    public ResourceDao(Connection connection) {
        this.connection = Objects.requireNonNull(connection);
    }

    private static final String SELECT =
            "SELECT r.*, e.equipmentType, e.engineHours, "
                    + "c.fullName, c.crewRole, c.availability "
                    + "FROM resources r "
                    + "LEFT JOIN equipment e ON e.id=r.id "
                    + "LEFT JOIN crew_members c ON c.id=r.id";

    private Resource read(ResultSet r) throws SQLException {

        int id = r.getInt("id");
        int station = r.getInt("currentStationId");
        int version = r.getInt("version");

        ResourceStatus status =
                ResourceStatus.valueOf(r.getString("status"));

        if (r.getString("equipmentType") != null) {

            return new Equipment(
                    id,
                    station,
                    status,
                    version,
                    EquipmentType.valueOf(
                            r.getString("equipmentType")),
                    r.getDouble("engineHours"),
                    r.getObject(
                            "last_status_update",
                            LocalDateTime.class)
            );
        }

        if (r.getString("crewRole") != null) {

            return new CrewMember(
                    id,
                    station,
                    status,
                    version,
                    r.getString("fullName"),
                    CrewRole.valueOf(r.getString("crewRole")),
                    ResourceStatus.valueOf(
                            r.getString("availability"))
            );
        }

        throw new IllegalStateException(
                "Resource subtype missing: " + id);
    }

    public List<Resource> lockResources(
            Connection tx, List<Integer> resourceIds) {

        List<Resource> list = new ArrayList<>();

        try (PreparedStatement p = tx.prepareStatement(
                SELECT + " WHERE r.id=? FOR UPDATE")) {

            for (int id : new TreeSet<>(resourceIds)) {

                p.setInt(1, id);

                try (ResultSet r = p.executeQuery()) {

                    if (r.next()) {
                        list.add(read(r));
                    }
                }
            }

            return list;

        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
    }

    public void reserveAll(Connection tx, int taskId,
                           List<Integer> resourceIds) {

        List<Resource> locked =
                lockResources(tx, resourceIds);

        if (locked.size() != resourceIds.size()
                || locked.stream().anyMatch(
                r -> !r.isAvailable())) {

            throw new IllegalStateException(
                    "Resource conflict");
        }

        try (
                PreparedStatement p = tx.prepareStatement(
                        "UPDATE resources "
                                + "SET status='Reserved', "
                                + "version=version+1, "
                                + "last_status_update=NOW(6) "
                                + "WHERE id=? AND status='Available'");

                PreparedStatement q = tx.prepareStatement(
                        "INSERT INTO task_resources "
                                + "(resourceId, taskId) VALUES (?, ?)");

                // FIX: Save the hourly rate on reservation.
                PreparedStatement usage = tx.prepareStatement(
                        "INSERT INTO resource_usage "
                                + "(taskId, resourceId, startedAt, hourlyRate) "
                                + "SELECT ?, r.id, NOW(6), "
                                + "COALESCE(e.hourlyRate, c.hourlyRate) "
                                + "FROM resources r "
                                + "LEFT JOIN equipment e ON e.id=r.id "
                                + "LEFT JOIN crew_members c ON c.id=r.id "
                                + "WHERE r.id=?")
        ) {

            for (Resource r : locked) {

                p.setInt(1, r.getId());

                if (p.executeUpdate() != 1) {
                    throw new IllegalStateException(
                            "Resource conflict");
                }

                q.setInt(1, r.getId());
                q.setInt(2, taskId);
                q.executeUpdate();

                usage.setInt(1, taskId);
                usage.setInt(2, r.getId());
                usage.executeUpdate();
            }

        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
    }

    public void releaseAll(Connection tx, int taskId) {

        try (
                PreparedStatement p = tx.prepareStatement(
                        "UPDATE resources r "
                                + "JOIN task_resources tr "
                                + "ON r.id=tr.resourceId "
                                + "SET r.status='Available', "
                                + "r.version=r.version+1, "
                                + "r.last_status_update=NOW(6) "
                                + "WHERE tr.taskId=? "
                                + "AND r.status='Reserved'");

                PreparedStatement q = tx.prepareStatement(
                        "DELETE FROM task_resources "
                                + "WHERE taskId=?");

                // FIX: Close the existing usage records.
                PreparedStatement usage = tx.prepareStatement(
                        "UPDATE resource_usage "
                                + "SET endedAt=NOW(6) "
                                + "WHERE taskId=? "
                                + "AND endedAt IS NULL")
        ) {

            p.setInt(1, taskId);
            p.executeUpdate();

            usage.setInt(1, taskId);
            usage.executeUpdate();

            q.setInt(1, taskId);
            q.executeUpdate();

            try (PreparedStatement pending = tx.prepareStatement(
                    "DELETE FROM pending_replacements WHERE taskId=?")) {

                pending.setInt(1, taskId);
                pending.executeUpdate();
            }

        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
    }

    public List<Resource> findAvailable() {

        String sql = SELECT
                + " WHERE r.status='Available' "
                + "AND (c.id IS NULL "
                + "OR c.availability='Available') "
                + "ORDER BY r.id";

        try (PreparedStatement p =
                     connection.prepareStatement(sql);

             ResultSet r = p.executeQuery()) {

            List<Resource> list = new ArrayList<>();

            while (r.next()) {
                list.add(read(r));
            }

            return list;

        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
    }

    public void updateStatus(int id, ResourceStatus status) {

        Objects.requireNonNull(status, "status");

        if (status == ResourceStatus.Reserved) {

            throw new IllegalArgumentException(
                    "Use reserveAll to reserve resources");
        }

        String sql = """
                UPDATE resources
                SET last_status_update =
                    CASE WHEN status <> ? THEN NOW(6)
                         ELSE last_status_update END,
                    status=?,
                    version=version+1
                WHERE id=?
                AND status<>'Reserved'
                AND NOT EXISTS (
                    SELECT 1 FROM task_resources tr
                    WHERE tr.resourceId=resources.id
                )
                """;

        try (PreparedStatement p =
                     connection.prepareStatement(sql)) {

            p.setString(1, status.name());
            p.setString(2, status.name());
            p.setInt(3, id);

            if (p.executeUpdate() != 1) {

                throw new IllegalStateException(
                        "Resource not found or assigned "
                                + "to a task: " + id);
            }

        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
    }

    public void moveEquipment(int id, int stationId) {

        String sql =
                "UPDATE resources r "
                        + "JOIN equipment e ON e.id=r.id "
                        + "SET r.currentStationId=?, "
                        + "r.version=r.version+1 "
                        + "WHERE r.id=?";

        try (PreparedStatement p =
                     connection.prepareStatement(sql)) {

            p.setInt(1, stationId);
            p.setInt(2, id);

            if (p.executeUpdate() != 1) {

                throw new IllegalStateException(
                        "Equipment not found: " + id);
            }

        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
    }

    public void startShift(int id, boolean available) {

        String sql =
                "UPDATE resources r "
                        + "JOIN crew_members c ON c.id=r.id "
                        + "SET c.availability=?, "
                        + "r.version=r.version+1 "
                        + "WHERE r.id=?";

        try (PreparedStatement p =
                     connection.prepareStatement(sql)) {

            p.setString(1, available
                    ? ResourceStatus.Available.name()
                    : ResourceStatus.Unavailable.name());

            p.setInt(2, id);

            if (p.executeUpdate() < 1) {

                throw new IllegalStateException(
                        "Crew member not found: " + id);
            }

        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
    }

    public List<Equipment> findAllEquipment() {

        List<Equipment> equipmentList = new ArrayList<>();

        String sql = SELECT
                + " WHERE e.id IS NOT NULL ORDER BY r.id";

        try (PreparedStatement p =
                     connection.prepareStatement(sql);

             ResultSet r = p.executeQuery()) {

            while (r.next()) {

                equipmentList.add((Equipment) read(r));
            }

            return equipmentList;

        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
    }

    // NEW: Atomic equipment update with optimistic locking.
    public boolean updateEquipment(
            int id,
            ResourceStatus status,
            int stationId,
            int expectedVersion) {

        Objects.requireNonNull(status, "status");

        if (id <= 0 || stationId <= 0
                || expectedVersion < 0) {

            throw new IllegalArgumentException(
                    "Invalid equipment details");
        }

        if (status != ResourceStatus.Available
                && status != ResourceStatus.Reserved
                && status != ResourceStatus.OutOfService) {

            throw new IllegalArgumentException(
                    "Invalid operational status");
        }

        String sql = """
            UPDATE resources
            SET last_status_update = NOW(6),
                status=?,
                currentStationId=?,
                version=version+1
            WHERE id=?
            AND version=?
            AND EXISTS (
                SELECT 1 FROM equipment e
                WHERE e.id=resources.id
            )
            AND NOT EXISTS (
                SELECT 1 FROM task_resources tr
                WHERE tr.resourceId=resources.id
            )
            """;

        try (PreparedStatement p =
                     connection.prepareStatement(sql)) {

            p.setString(1, status.name());
            p.setInt(2, stationId);
            p.setInt(3, id);
            p.setInt(4, expectedVersion);

            return p.executeUpdate() == 1;

        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
    }

    public Integer findAssignedTaskId(Connection tx, int resourceId) {

        String sql = """
            SELECT taskId
            FROM task_resources
            WHERE resourceId = ?
            """;

        try (PreparedStatement p = tx.prepareStatement(sql)) {

            p.setInt(1, resourceId);

            try (ResultSet r = p.executeQuery()) {

                return r.next() ? r.getInt("taskId") : null;
            }

        } catch (SQLException e) {

            throw new IllegalStateException(e);
        }
    }

    public Integer lockAssignedTaskId(Connection tx, int resourceId) {

        String sql = """
            SELECT taskId
            FROM task_resources
            WHERE resourceId = ?
            FOR UPDATE
            """;

        try (PreparedStatement p = tx.prepareStatement(sql)) {

            p.setInt(1, resourceId);

            try (ResultSet r = p.executeQuery()) {

                return r.next() ? r.getInt("taskId") : null;
            }

        } catch (SQLException e) {

            throw new IllegalStateException(e);
        }
    }

    public void reportFailure(Connection tx, int id) {

        List<Resource> locked =
                lockResources(tx, List.of(id));

        if (locked.isEmpty()
                || !(locked.get(0) instanceof Equipment)) {

            throw new IllegalStateException(
                    "Equipment not found: " + id);
        }

        savePendingReplacement(tx, id);

        try (
                PreparedStatement usage = tx.prepareStatement(
                        """
                        UPDATE resource_usage ru
                        JOIN task_resources tr
                        ON ru.taskId = tr.taskId
                        AND ru.resourceId = tr.resourceId
                        SET ru.endedAt = NOW(6)
                        WHERE ru.resourceId = ?
                        AND ru.endedAt IS NULL
                        """);

                PreparedStatement detach = tx.prepareStatement(
                        """
                        DELETE FROM task_resources
                        WHERE resourceId = ?
                        """);

                PreparedStatement update = tx.prepareStatement(
                        """
                        UPDATE resources
                        SET last_status_update =
                            CASE WHEN status <> 'OutOfService'
                                 THEN NOW(6)
                                 ELSE last_status_update END,
                            status = 'OutOfService',
                            version = version + 1
                        WHERE id = ?
                        """)
        ) {

            // 1. End the resource usage record.
            usage.setInt(1, id);
            usage.executeUpdate();

            // 2. Detach the failed resource from its task.
            detach.setInt(1, id);
            detach.executeUpdate();

            // 3. Mark the resource as out of service.
            update.setInt(1, id);

            if (update.executeUpdate() != 1) {
                throw new IllegalStateException(
                        "Resource failure update failed");
            }

        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
    }

    public void savePendingReplacement(
            Connection tx, int failedResourceId) {

        String sql = """
                INSERT INTO pending_replacements
                    (taskId, failedResourceId)
                SELECT tr.taskId, tr.resourceId
                FROM task_resources tr
                JOIN tasks t ON t.id = tr.taskId
                WHERE tr.resourceId = ?
                AND t.status = 'Active'
                ON DUPLICATE KEY UPDATE
                    reportedAt = pending_replacements.reportedAt
                """;

        try (PreparedStatement p = tx.prepareStatement(sql)) {

            p.setInt(1, failedResourceId);
            p.executeUpdate();

        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
    }

    public boolean hasPendingReplacement(
            Connection tx,
            int taskId,
            int failedResourceId) {

        String sql =
                "SELECT taskId FROM pending_replacements "
                        + "WHERE taskId=? AND failedResourceId=? "
                        + "FOR UPDATE";

        try (PreparedStatement p = tx.prepareStatement(sql)) {

            p.setInt(1, taskId);
            p.setInt(2, failedResourceId);

            try (ResultSet r = p.executeQuery()) {
                return r.next();
            }

        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
    }

    public void removePendingReplacement(
            Connection tx,
            int taskId,
            int failedResourceId) {

        String sql =
                "DELETE FROM pending_replacements "
                        + "WHERE taskId=? AND failedResourceId=?";

        try (PreparedStatement p = tx.prepareStatement(sql)) {

            p.setInt(1, taskId);
            p.setInt(2, failedResourceId);

            if (p.executeUpdate() != 1) {
                throw new IllegalStateException(
                        "Pending replacement not found");
            }

        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
    }

    // The caller must lock and validate the active task in the same transaction.
    public boolean replaceResource(
            Connection tx,
            int taskId,
            int failedResourceId,
            int replacementId) {

        if (taskId <= 0
                || failedResourceId <= 0
                || replacementId <= 0
                || failedResourceId == replacementId) {

            return false;
        }

        List<Resource> locked = lockResources(
                tx,
                List.of(failedResourceId, replacementId));

        Equipment failed = null;
        Equipment replacement = null;

        for (Resource resource : locked) {

            if (resource instanceof Equipment equipment) {

                if (equipment.getId() == failedResourceId) {
                    failed = equipment;
                }

                if (equipment.getId() == replacementId) {
                    replacement = equipment;
                }
            }
        }

        if (failed == null
                || replacement == null
                || failed.getEquipmentType()
                != replacement.getEquipmentType()
                || !replacement.isAvailable()
                || !hasPendingReplacement(
                tx, taskId, failedResourceId)) {

            return false;
        }

        reserveAll(tx, taskId, List.of(replacementId));

        removePendingReplacement(
                tx, taskId, failedResourceId);

        return true;
    }

    public Connection getConnection() {
        return connection;
    }
}