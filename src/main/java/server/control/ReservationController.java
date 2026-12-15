package server.control;

import common.entity.*;
import server.dao.*;

import java.sql.Connection;
import java.util.*;
import java.util.function.*;

/** Reserves the whole resource package of a task in one transaction: all or nothing. */
public class ReservationController {

    @FunctionalInterface
    public interface AuditAction {
        void record(Connection tx, int userId, Task task, List<Integer> resourceIds);
    }

    private final TaskDao tasks;
    private final ResourceDao resources;
    private final IntPredicate dispatcherAuthorized;
    private final AuditAction audit;
    private final Runnable broadcast;

    // Integration supplies authenticated role check, transactional audit and OCSF broadcast.
    public ReservationController(TaskDao tasks,
                                 ResourceDao resources,
                                 IntPredicate dispatcherAuthorized,
                                 AuditAction audit,
                                 Runnable broadcast) {
        this.tasks = Objects.requireNonNull(tasks);
        this.resources = Objects.requireNonNull(resources);
        this.dispatcherAuthorized = Objects.requireNonNull(dispatcherAuthorized);
        this.audit = Objects.requireNonNull(audit);
        this.broadcast = Objects.requireNonNull(broadcast);
    }

    public boolean reserve(int userId, int taskId, List<Integer> resourceIds) {
        if (!dispatcherAuthorized.test(userId)
                || resourceIds == null
                || resourceIds.isEmpty()
                || resourceIds.stream().anyMatch(Objects::isNull)
                || new HashSet<>(resourceIds).size() != resourceIds.size()) {
            return false;
        }

        Connection tx = tasks.begin();

        try {
            // Lock the task and the resources, so no one else can change them until commit.
            Task task = tasks.lockTask(tx, taskId);
            List<Resource> locked = resources.lockResources(tx, resourceIds);

            if (task == null
                    || task.getStatus() != TaskStatus.Ready
                    || locked.size() != resourceIds.size()
                    || locked.stream().anyMatch(r -> !r.isAvailable())
                    || !validatePackage(task, locked)) {
                tasks.rollback(tx);
                return false;
            }

            resources.reserveAll(tx, taskId, resourceIds);
            task.activate();
            tasks.save(tx, task);
            audit.record(tx, userId, task, resourceIds);
            tasks.commit(tx);

        } catch (RuntimeException e) {
            try {
                tasks.rollback(tx);
            } catch (RuntimeException rollback) {
                e.addSuppressed(rollback);
            }
            throw e;
        }

        broadcast.run();
        return true;
    }

    public boolean replaceResource(int userId,
                                   int taskId,
                                   int failedResourceId,
                                   int replacementId) {

        if (!dispatcherAuthorized.test(userId)
                || taskId <= 0
                || failedResourceId <= 0
                || replacementId <= 0
                || failedResourceId == replacementId) {

            return false;
        }

        Connection tx = tasks.begin();

        try {

            Task task = tasks.lockTask(tx, taskId);

            if (task == null
                    || task.getStatus() != TaskStatus.Active) {

                tasks.rollback(tx);
                return false;
            }

            if (!resources.replaceResource(
                    tx,
                    taskId,
                    failedResourceId,
                    replacementId)) {

                tasks.rollback(tx);
                return false;
            }

            AuditController auditController =
                    new AuditController(
                            new AuditLogDao(tx),
                            user -> false
                    );

            auditController.record(
                    tx,
                    userId,
                    AuditController.REPLACE_RESOURCE,
                    AuditController.TASK,
                    taskId
            );

            auditController.record(
                    tx,
                    userId,
                    AuditController.REPLACE_RESOURCE,
                    AuditController.RESOURCE,
                    replacementId
            );

            tasks.commit(tx);

        } catch (RuntimeException e) {

            try {
                tasks.rollback(tx);
            } catch (RuntimeException rollbackError) {
                e.addSuppressed(rollbackError);
            }

            throw e;
        }

        broadcast.run();

        return true;
    }

    public boolean validatePackage(Task task, List<Resource> resources) {
        return task != null
                && task.getResourcePackage() != null
                && task.getResourcePackage().matches(resources);
    }
}
