package server.control;

import common.entity.AuditLogEntry;
import common.entity.Task;
import server.dao.AuditLogDao;

import java.sql.Connection;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;
import java.util.function.IntPredicate;

/**
 * Records every state change in the audit log,
 * and lets only the System Administrator read it.
 */
public class AuditController {

    // Action names written to the audit log.
    public static final String RESERVE = "RESERVE";
    public static final String COMPLETE = "COMPLETE";
    public static final String CANCEL = "CANCEL";
    public static final String PROMOTE_READY = "PROMOTE_READY";
    public static final String REPORT_FAILURE = "REPORT_FAILURE";
    public static final String REPLACE_RESOURCE = "REPLACE_RESOURCE";

    // Entity types written to the audit log.
    public static final String TASK = "Task";
    public static final String RESOURCE = "Resource";

    private static final int MAX_ENTRIES = 500;

    private final AuditLogDao auditLogDao;
    private final IntPredicate isAdministrator;

    // isAdministrator: given a userId, returns true if that user is the System Administrator.
    public AuditController(AuditLogDao auditLogDao, IntPredicate isAdministrator) {
        this.auditLogDao = Objects.requireNonNull(auditLogDao);
        this.isAdministrator = Objects.requireNonNull(isAdministrator);
    }

    /**
     * Writes one entry inside the caller's open transaction (tx),
     * so it is saved only if the caller commits.
     */
    public void record(Connection tx, int userId, String action,
                       String entityType, int entityId) {
        AuditLogEntry entry = new AuditLogEntry(
                LocalDateTime.now(), userId, action, entityType, entityId);
        auditLogDao.insert(tx, entry);
    }

    /**
     * Same signature as ReservationController.AuditAction, so the reservation
     * flow can pass it as: auditController::recordReservation
     */
    public void recordReservation(Connection tx, int userId,
                                  Task task, List<Integer> resourceIds) {
        record(tx, userId, RESERVE, TASK, task.getId());
        for (int resourceId : resourceIds) {
            record(tx, userId, RESERVE, RESOURCE, resourceId);
        }
    }

    /**
     * Returns the newest entries. Only the System Administrator may read the log.
     */
    public List<AuditLogEntry> getRecentEntries(int userId, int limit) {
        if (!isAdministrator.test(userId)) {
            throw new SecurityException("Only the System Administrator may view the audit log");
        }
        int safeLimit = Math.max(1, Math.min(limit, MAX_ENTRIES));
        return auditLogDao.findRecent(safeLimit);
    }
}
