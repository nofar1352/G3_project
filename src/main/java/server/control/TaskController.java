package server.control;

import common.entity.Task;
import common.entity.TaskStatus;
import server.dao.ResourceDao;
import server.dao.TaskDao;

import java.sql.Connection;
import java.util.List;
import java.util.Objects;
import java.util.function.IntPredicate;

/**
 * Task life-cycle after reservation:
 * - completion by the assigned Field Commander (FR-03, AT-03, AT-04)
 * - cancellation by a Dispatcher, including every task that depends on it.
 * Each change runs in one JDBC transaction and is broadcast only after commit.
 */
public class TaskController {

    // Outcome of a completion request, so the server can send a clear answer.
    public enum CompletionResult {
        COMPLETED,
        NOT_FOUND,
        NOT_ACTIVE,
        NOT_AUTHORIZED
    }

    private final TaskDao taskDao;
    private final ResourceDao resourceDao;
    private final AuditController auditController;
    private final IntPredicate isDispatcher;
    private final Runnable broadcast;

    // isDispatcher: role check for a userId. broadcast: tells all clients to refresh.
    public TaskController(TaskDao taskDao, ResourceDao resourceDao,
                          AuditController auditController,
                          IntPredicate isDispatcher, Runnable broadcast) {
        this.taskDao = Objects.requireNonNull(taskDao);
        this.resourceDao = Objects.requireNonNull(resourceDao);
        this.auditController = Objects.requireNonNull(auditController);
        this.isDispatcher = Objects.requireNonNull(isDispatcher);
        this.broadcast = Objects.requireNonNull(broadcast);
    }

    /**
     * Only the Field Commander reserved for an Active task may complete it.
     * Success: task -> Completed, its resources are released, and each
     * Blocked dependent whose predecessors are all Completed -> Ready.
     * Rejection: rollback, nothing changes.
     *
     * Assumption: a Field Commander's user account id equals their crew member id.
     */
    public CompletionResult completeTask(int userId, int taskId) {
        Connection tx = taskDao.begin();
        try {
            // 1. Lock the task row so no one else changes it meanwhile.
            Task task = taskDao.lockTask(tx, taskId);
            if (task == null) {
                taskDao.rollback(tx);
                return CompletionResult.NOT_FOUND;
            }
            if (task.getStatus() != TaskStatus.Active) {
                taskDao.rollback(tx);
                return CompletionResult.NOT_ACTIVE;
            }

            // 2. Only the assigned Field Commander may complete it (AT-04).
            Integer commanderId = taskDao.findAssignedCommanderId(tx, taskId);
            if (commanderId == null || commanderId != userId) {
                taskDao.rollback(tx);
                return CompletionResult.NOT_AUTHORIZED;
            }

            // 3. Complete the task and release its resources (AT-03).
            task.complete();
            taskDao.save(tx, task);
            resourceDao.releaseAll(tx, taskId);
            auditController.record(tx, userId, AuditController.COMPLETE,
                    AuditController.TASK, taskId);

            // 4. Promote dependents that are now unblocked.
            promoteReadyDependents(tx, userId, taskId);

            taskDao.commit(tx);
        } catch (RuntimeException e) {
            rollbackQuietly(tx, e);
            throw e;
        }

        // 5. Only after commit: tell every connected client to refresh.
        broadcast.run();
        return CompletionResult.COMPLETED;
    }

    // A dependent becomes Ready only when ALL its predecessors are Completed.
    private void promoteReadyDependents(Connection tx, int userId, int completedTaskId) {
        for (Task dependent : taskDao.findDependents(tx, completedTaskId)) {
            if (dependent.getStatus() == TaskStatus.Blocked
                    && taskDao.allPredecessorsCompleted(tx, dependent.getId())) {
                dependent.markReady();
                taskDao.save(tx, dependent);
                auditController.record(tx, userId, AuditController.PROMOTE_READY,
                        AuditController.TASK, dependent.getId());
            }
        }
    }

    /**
     * How many tasks a cancellation would affect (the task and its unfinished successors).
     * The Dispatcher sees this number before confirming.
     */
    public int countCancellation(int userId, int taskId) {
        requireDispatcher(userId);
        return taskDao.countCascade(taskId);
    }

    /**
     * Cancels the task and every unfinished task that depends on it,
     * releasing the resources of those that were Active.
     * Returns how many tasks were cancelled (0 if missing or already finished).
     */
    public int cancelTask(int userId, int taskId) {
        requireDispatcher(userId);

        List<Task> affected;
        Connection tx = taskDao.begin();
        try {
            Task root = taskDao.lockTask(tx, taskId);
            if (root == null || root.isTerminal()) {
                taskDao.rollback(tx);
                return 0;
            }

            affected = taskDao.findCascade(tx, taskId);
            for (Task task : affected) {
                if (task.getStatus() == TaskStatus.Active) {
                    resourceDao.releaseAll(tx, task.getId());
                }
                task.cancel();
                taskDao.save(tx, task);
                auditController.record(tx, userId, AuditController.CANCEL,
                        AuditController.TASK, task.getId());
            }

            taskDao.commit(tx);
        } catch (RuntimeException e) {
            rollbackQuietly(tx, e);
            throw e;
        }

        broadcast.run();
        return affected.size();
    }

    private void requireDispatcher(int userId) {
        if (!isDispatcher.test(userId)) {
            throw new SecurityException("Only a Dispatcher may cancel tasks");
        }
    }

    // Roll back after an error without hiding the original error.
    private void rollbackQuietly(Connection tx, RuntimeException cause) {
        try {
            taskDao.rollback(tx);
        } catch (RuntimeException rollbackError) {
            cause.addSuppressed(rollbackError);
        }
    }
}
