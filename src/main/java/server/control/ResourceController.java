package server.control;

import common.entity.Equipment;
import common.entity.ResourceStatus;

import server.dao.ResourceDao;
import server.dao.TaskDao;
import server.dao.AuditLogDao;

import server.dao.UserAccountDao;
import java.sql.Connection;
import java.util.List;
import java.util.Objects;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;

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

        resourceDao.updateStatus(id, status);
    }

    public void moveEquipment(int userId, int id,
                              int stationId) {

        if (userId <= 0 || id <= 0 || stationId <= 0) {

            throw new IllegalArgumentException(
                    "Invalid user, equipment or station ID");
        }

        resourceDao.moveEquipment(id, stationId);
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

        resourceDao.startShift(id, available);
    }

    // Report failure in a single transaction.
    public Integer reportFailure(int userId, int id) {

        if (userId <= 0 || id <= 0) {
            throw new IllegalArgumentException(
                    "Invalid user or resource ID");
        }

        Connection connection = resourceDao.getConnection();

        TaskDao taskDao = new TaskDao(connection);

        AuditController auditController =
                new AuditController(
                        new AuditLogDao(connection),
                        user -> false
                );

        Connection tx = taskDao.begin();

        try {

            // UPDATED: Save the affected task ID.
            Integer taskId = resourceDao.reportFailure(tx, id);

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

        return resourceDao.updateEquipment(
                id,
                status,
                stationId,
                expectedVersion
        );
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
}