package server.control;

import common.entity.CrewMember;
import common.entity.Equipment;
import common.entity.ResourceStatus;
import common.entity.UserRole;
import common.entity.Task;
import common.entity.TaskStatus;

import server.dao.ResourceDao;
import server.dao.TaskDao;
import server.dao.AuditLogDao;
import server.dao.UserAccountDao;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.util.Objects;
import java.util.function.BooleanSupplier;
import java.math.BigDecimal;

public class ResourceController {

    private final ResourceDao resourceDao;

    public ResourceController(ResourceDao resourceDao) {
        this.resourceDao = Objects.requireNonNull(resourceDao);
    }

    public List<Equipment> getAllEquipment() {
        return resourceDao.findAllEquipment();
    }

    public void updateStatus(int userId, int id,
                             ResourceStatus status) {

        if (userId <= 0 || id <= 0) {
            throw new IllegalArgumentException(
                    "Invalid user or resource ID");
        }

        Objects.requireNonNull(status, "Status is required");

        audited(userId, AuditController.UPDATE_STATUS, id, () -> {
            resourceDao.updateStatus(id, status);
            return true;
        });
    }

    public void moveEquipment(int userId, int id,
                              int stationId) {

        if (userId <= 0 || id <= 0 || stationId <= 0) {
            throw new IllegalArgumentException(
                    "Invalid user, equipment or station ID");
        }

        audited(userId, AuditController.MOVE_EQUIPMENT, id, () -> {
            resourceDao.moveEquipment(id, stationId);
            return true;
        });
    }

    public void startShift(int userId, int id,
                           boolean available) {

        if (userId <= 0 || id <= 0) {
            throw new IllegalArgumentException(
                    "Invalid user or crew member ID");
        }

        UserAccountDao userAccountDao =
                new UserAccountDao(resourceDao.getConnection());

        Integer crewMemberId =
                userAccountDao.findCrewMemberId(userId);

        // Verify that the user updates only their own availability.
        if (crewMemberId == null || crewMemberId != id) {
            throw new SecurityException(
                    "You can only update your own availability");
        }

        audited(userId, AuditController.UPDATE_SHIFT, id, () -> {
            resourceDao.startShift(id, available);
            return true;
        });
    }

    public List<CrewMember> getAllCrewMembers() {
        return resourceDao.findAllCrewMembers();
    }

    // Exceptional availability (vacation, illness), set by the Logistics Officer for any crew member.
    // A member who is reserved now finishes the task, and is not offered for new tasks.
    public void updateCrewAvailability(int userId, int crewMemberId, boolean available) {

        if (userId <= 0 || crewMemberId <= 0) {
            throw new IllegalArgumentException(
                    "Invalid user or crew member ID");
        }

        audited(userId, AuditController.UPDATE_AVAILABILITY, crewMemberId, () -> {
            resourceDao.startShift(crewMemberId, available);
            return true;
        });
    }

    // Report failure in a single transaction.
    public Integer reportFailure(int userId, int id) {

        if (userId <= 0 || id <= 0) {
            throw new IllegalArgumentException(
                    "Invalid user or resource ID");
        }

        Connection connection = resourceDao.getConnection();

        AuthenticationController authenticationController =
                new AuthenticationController(connection);

        if (!authenticationController.authorize(
                userId, UserRole.FieldCrewMember)
                && !authenticationController.authorize(
                userId, UserRole.FieldCommander)) {

            throw new SecurityException(
                    "User is not authorized to report failure");
        }

        UserAccountDao userAccountDao =
                new UserAccountDao(connection);

        TaskDao taskDao = new TaskDao(connection);

        AuditController auditController =
                new AuditController(
                        new AuditLogDao(connection),
                        user -> false
                );

        Connection tx = taskDao.begin();

        try {

            Integer crewMemberId =
                    userAccountDao.findCrewMemberId(userId);

            if (crewMemberId == null) {
                throw new SecurityException(
                        "User is not linked to a crew member");
            }

            Integer taskId =
                    resourceDao.findAssignedTaskId(tx, id);

            if (taskId == null) {
                throw new IllegalStateException(
                        "Equipment is not assigned to a task");
            }

            Task task = taskDao.lockTask(tx, taskId);

            if (task == null
                    || task.getStatus() != TaskStatus.Active) {

                throw new IllegalStateException(
                        "Task is not active");
            }

            resourceDao.lockResources(
                    tx, List.of(id, crewMemberId));

            Integer currentTaskId =
                    resourceDao.lockAssignedTaskId(tx, id);

            if (!Objects.equals(taskId, currentTaskId)) {
                throw new IllegalStateException(
                        "Resource assignment has changed");
            }

            Integer crewTaskId =
                    resourceDao.lockAssignedTaskId(
                            tx, crewMemberId);

            if (!Objects.equals(taskId, crewTaskId)) {
                throw new SecurityException(
                        "Crew member is not assigned to this task");
            }

            resourceDao.reportFailure(tx, id);

            auditController.record(
                    tx,
                    userId,
                    AuditController.REPORT_FAILURE,
                    AuditController.RESOURCE,
                    id
            );

            taskDao.commit(tx);

            // UPDATED: Return the task ID only after commit.
            return taskId;

        } catch (RuntimeException e) {

            try {
                taskDao.rollback(tx);
            } catch (RuntimeException rollbackError) {
                e.addSuppressed(rollbackError);
            }

            throw e;
        }
    }

    public boolean updateEquipment(
            int userId,
            int id,
            ResourceStatus status,
            int stationId,
            int expectedVersion) {

        if (userId <= 0 || id <= 0
                || stationId <= 0 || expectedVersion < 0
                || status == null) {

            throw new IllegalArgumentException(
                    "Invalid equipment update details");
        }

        return audited(userId, AuditController.UPDATE_EQUIPMENT, id, () ->
                resourceDao.updateEquipment(
                        id, status, stationId, expectedVersion));
    }

    public void updateUsage(
            int userId,
            int taskId,
            int usageId,
            BigDecimal usageHours,
            BigDecimal consumableCost) {

        if (userId <= 0 || taskId <= 0 || usageId <= 0) {
            throw new IllegalArgumentException(
                    "Invalid usage details");
        }

        Connection db = resourceDao.getConnection();

        try {
            db.setAutoCommit(false);

            try {
                if (!resourceDao.isAssignedCommander(
                        userId, taskId)) {

                    throw new SecurityException(
                            "Only the assigned Field Commander "
                                    + "may update usage data");
                }

                resourceDao.updateUsage(
                        taskId,
                        usageId,
                        usageHours,
                        consumableCost);

                new AuditController(new AuditLogDao(db), user -> false)
                        .record(db, userId, AuditController.UPDATE_USAGE,
                                AuditController.TASK, taskId);

                db.commit();

            } catch (RuntimeException | SQLException e) {

                db.rollback();
                throw e;

            } finally {

                db.setAutoCommit(true);
            }

        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
    }

    public List<String> findUsageByTask(int userId, int taskId) {

        if (userId <= 0 || taskId <= 0) {
            throw new IllegalArgumentException(
                    "Invalid user or task ID");
        }

        Connection db = resourceDao.getConnection();

        try {
            db.setAutoCommit(false);

            try {
                if (!resourceDao.isAssignedCommander(userId, taskId)) {

                    throw new SecurityException(
                            "Only the assigned Field Commander "
                                    + "may view usage records");
                }

                List<String> records =
                        resourceDao.findUsageByTask(taskId);

                db.commit();

                return records;

            } catch (RuntimeException | SQLException e) {

                db.rollback();
                throw e;

            } finally {

                db.setAutoCommit(true);
            }

        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
    }

    // Runs one resource change and its audit entry in a single transaction.
    // change returns false when nothing was updated (conflict): then nothing is saved.
    private boolean audited(int userId, String action, int resourceId,
                            BooleanSupplier change) {

        TaskDao transactions = new TaskDao(resourceDao.getConnection());
        Connection tx = transactions.begin();

        try {

            if (!change.getAsBoolean()) {
                transactions.rollback(tx);
                return false;
            }

            new AuditController(new AuditLogDao(tx), user -> false)
                    .record(tx, userId, action,
                            AuditController.RESOURCE, resourceId);

            transactions.commit(tx);
            return true;

        } catch (RuntimeException e) {

            transactions.rollback(tx);
            throw e;
        }
    }
}
