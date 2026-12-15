package server.dao;

import common.entity.*;

import java.sql.*;
import java.util.*;
import java.time.LocalDateTime;
import java.math.BigDecimal;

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

                PreparedStatement usage = tx.prepareStatement(
                        """
                        UPDATE resource_usage ru
                        LEFT JOIN crew_members c
                            ON c.id = ru.resourceId
                        SET ru.endedAt = NOW(6),
                            ru.usageHours = CASE
                                WHEN c.id IS NOT NULL THEN
                                    TIMESTAMPDIFF(
                                        MICROSECOND, ru.startedAt, NOW(6)
                                    ) / 3600000000.0
                                ELSE ru.usageHours
                            END
                        WHERE ru.taskId = ?
                        AND ru.endedAt IS NULL
                        """)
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

    public Integer reportFailure(Connection tx, int id) {

        List<Resource> locked =
                lockResources(tx, List.of(id));

        if (locked.isEmpty()) {
            throw new IllegalStateException(
                    "Equipment not found: " + id);
        }

        if (!(locked.get(0) instanceof Equipment)) {
            throw new IllegalArgumentException(
                    "Only equipment failures can be reported");
        }

        Integer taskId = lockAssignedTaskId(tx, id);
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
        return taskId;
    }

    public void updateUsage(
            int taskId,
            int usageId,
            BigDecimal usageHours,
            BigDecimal consumableCost) {

        Objects.requireNonNull(usageHours);
        Objects.requireNonNull(consumableCost);

        if (taskId <= 0 || usageId <= 0
                || usageHours.signum() < 0
                || consumableCost.signum() < 0) {

            throw new IllegalArgumentException(
                    "Invalid usage data");
        }

        String sql = """
            UPDATE resource_usage ru
            JOIN tasks t ON t.id = ru.taskId
            JOIN events ev ON ev.id = t.eventId
            LEFT JOIN equipment e ON e.id = ru.resourceId
            SET ru.usageHours = CASE
                    WHEN e.id IS NOT NULL THEN ?
                    ELSE ru.usageHours
                END,
                ru.consumableCost = ?
            WHERE ru.id = ?
            AND ru.taskId = ?
            AND ev.status = 'Open'
            AND t.status IN ('Active', 'Cancelled')
            """;

        try (PreparedStatement p =
                     connection.prepareStatement(sql)) {

            p.setBigDecimal(1, usageHours);
            p.setBigDecimal(2, consumableCost);
            p.setInt(3, usageId);
            p.setInt(4, taskId);

            if (p.executeUpdate() != 1) {

                throw new IllegalStateException(
                        "Usage record cannot be updated");
            }

        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
    }

    public boolean isAssignedCommander(int userId, int taskId) {

        String sql = """
                SELECT 1
                FROM tasks t
                JOIN events ev ON ev.id = t.eventId
                JOIN user_accounts ua ON ua.id = ?
                JOIN crew_members c ON c.id = ua.crewMemberId
                WHERE t.id = ?
                AND ev.status = 'Open'
                AND ua.role = 'FieldCommander'
                AND c.crewRole = 'FieldCommander'
                AND (
                    (t.status = 'Active' AND EXISTS (
                        SELECT 1 FROM task_resources tr
                        WHERE tr.taskId = t.id
                        AND tr.resourceId = c.id
                    ))
                    OR
                    (t.status = 'Cancelled' AND EXISTS (
                        SELECT 1 FROM resource_usage ru
                        WHERE ru.taskId = t.id
                        AND ru.resourceId = c.id
                    ))
                )
                FOR UPDATE
                """;

        try (PreparedStatement p =
                     connection.prepareStatement(sql)) {

            p.setInt(1, userId);
            p.setInt(2, taskId);

            try (ResultSet rs = p.executeQuery()) {
                return rs.next();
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

    public List<String> findUsageByTask(int taskId) {

        String sql = """
            SELECT ru.id, ru.resourceId,
                   e.equipmentType, c.fullName,
                   ru.usageHours, ru.consumableCost
            FROM resource_usage ru
            LEFT JOIN equipment e
                ON e.id = ru.resourceId
            LEFT JOIN crew_members c
                ON c.id = ru.resourceId
            WHERE ru.taskId = ?
            ORDER BY ru.id
            """;

        List<String> records = new ArrayList<>();

        try (PreparedStatement p =
                     connection.prepareStatement(sql)) {

            p.setInt(1, taskId);

            try (ResultSet rs = p.executeQuery()) {

                while (rs.next()) {

                    String resourceName =
                            rs.getString("equipmentType");

                    if (resourceName == null) {
                        resourceName = rs.getString("fullName");
                    }

                    records.add(
                            rs.getInt("id")
                                    + " | Resource: "
                                    + rs.getInt("resourceId")
                                    + " | " + resourceName
                                    + " | Hours: "
                                    + rs.getBigDecimal("usageHours")
                                    + " | Cost: "
                                    + rs.getBigDecimal("consumableCost")
                    );
                }
            }

            return records;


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

    public boolean hasCompleteUsageData(Connection tx, int taskId) {

        String sql = """
            SELECT COUNT(*) AS total,
                   COALESCE(SUM(CASE WHEN (
                ru.hourlyRate IS NULL
                OR ru.hourlyRate < 0
                OR ru.consumableCost IS NULL
                OR ru.consumableCost < 0
                OR (
                    e.id IS NOT NULL
                    AND (
                        ru.usageHours IS NULL
                        OR ru.usageHours < 0
                    )
                )
            ) THEN 1 ELSE 0 END), 0) AS missing
            FROM resource_usage ru
            LEFT JOIN equipment e
                ON e.id = ru.resourceId
            WHERE ru.taskId = ?
            """;

        try (PreparedStatement p = tx.prepareStatement(sql)) {

            p.setInt(1, taskId);

            try (ResultSet rs = p.executeQuery()) {
                return rs.next()
                        && rs.getInt("total") > 0
                        && rs.getInt("missing") == 0;
            }

        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
    }

    // ------------------------------------------------------------------
    // Initial data loading (AuthenticationController.loadInitialData)
    // ------------------------------------------------------------------

    public void insertResource(int id, int stationId, String status) {
        try (PreparedStatement p = connection.prepareStatement(
                "INSERT INTO resources (id, currentStationId, status, version) VALUES (?, ?, ?, 0)")) {
            p.setInt(1, id);
            p.setInt(2, stationId);
            p.setString(3, status);
            p.executeUpdate();
        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
    }

    public void insertEquipment(int id, String type, double engineHours, BigDecimal hourlyRate) {
        try (PreparedStatement p = connection.prepareStatement(
                "INSERT INTO equipment (id, equipmentType, engineHours, hourlyRate) VALUES (?, ?, ?, ?)")) {
            p.setInt(1, id);
            p.setString(2, type);
            p.setDouble(3, engineHours);
            p.setBigDecimal(4, hourlyRate);
            p.executeUpdate();
        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
    }

    public void insertCrewMember(int id, String fullName, String crewRole,
                                 String availability, BigDecimal hourlyRate) {
        try (PreparedStatement p = connection.prepareStatement(
                "INSERT INTO crew_members (id, fullName, crewRole, availability, hourlyRate) "
                        + "VALUES (?, ?, ?, ?, ?)")) {
            p.setInt(1, id);
            p.setString(2, fullName);
            p.setString(3, crewRole);
            p.setString(4, availability);
            p.setBigDecimal(5, hourlyRate);
            p.executeUpdate();
        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
    }

    public List<CrewMember> findAllCrewMembers() {
        try (PreparedStatement p = connection.prepareStatement(
                SELECT + " WHERE c.id IS NOT NULL ORDER BY r.id");
             ResultSet r = p.executeQuery()) {
            List<CrewMember> crew = new ArrayList<>();
            while (r.next()) {
                crew.add((CrewMember) read(r));
            }
            return crew;
        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
    }
}
