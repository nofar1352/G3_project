package server.control;

import common.entity.*;
import server.dao.EventDao;
import server.dao.TaskDao;

import java.sql.Connection;
import java.time.Duration;
import java.util.*;

/**
 * Builds the task tree of an open event: creates tasks and changes dependencies.
 * Rules: dependencies stay inside one event, form a DAG (no cycles), and may be
 * changed only while the task is Blocked. Each operation is one transaction.
 */
public class TaskPlanningController {

    private final TaskDao taskDao;
    private final EventDao eventDao;
    private final AuditController auditController;
    private final Runnable broadcast;

    public TaskPlanningController(TaskDao taskDao, EventDao eventDao,
                                  AuditController auditController, Runnable broadcast) {
        this.taskDao = Objects.requireNonNull(taskDao);
        this.eventDao = Objects.requireNonNull(eventDao);
        this.auditController = Objects.requireNonNull(auditController);
        this.broadcast = Objects.requireNonNull(broadcast);
    }

    /**
     * Creates a task and returns its id. It starts Ready when it has no open
     * predecessors, otherwise Blocked.
     */
    public int createTask(int userId, int eventId, String name, Duration estimatedDuration,
                          List<String> requirements, List<Integer> predecessorIds) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Task name is required");
        }
        if (estimatedDuration == null || estimatedDuration.isNegative() || estimatedDuration.isZero()) {
            throw new IllegalArgumentException("Estimated duration must be positive");
        }
        new ResourcePackage(0, requirements);   // validates types and exactly one FieldCommander
        Set<Integer> predecessors = new TreeSet<>(predecessorIds);

        int taskId;
        Connection tx = taskDao.begin();
        try {
            Map<Integer, TaskStatus> tasks = lockOpenEvent(tx, eventId);
            checkPredecessors(tasks, predecessors);

            TaskStatus status = allCompleted(tasks, predecessors) ? TaskStatus.Ready : TaskStatus.Blocked;
            taskId = taskDao.insert(tx, eventId, name.trim(), estimatedDuration, status, requirements);
            taskDao.replaceDependencies(tx, taskId, predecessors);
            auditController.record(tx, userId, AuditController.CREATE, AuditController.TASK, taskId);
            taskDao.commit(tx);
        } catch (RuntimeException e) {
            rollbackQuietly(tx, e);
            throw e;
        }
        broadcast.run();
        return taskId;
    }

    /**
     * Replaces all predecessors of a Blocked task. A change that would create
     * a cycle is rejected. The task becomes Ready if no open predecessor is left.
     */
    public TaskStatus changeDependencies(int userId, int taskId, List<Integer> predecessorIds) {
        Set<Integer> predecessors = new TreeSet<>(predecessorIds);

        TaskStatus result;
        Connection tx = taskDao.begin();
        try {
            Integer eventId = taskDao.findEventId(tx, taskId);
            if (eventId == null) {
                throw new IllegalArgumentException("Task " + taskId + " not found");
            }
            Map<Integer, TaskStatus> tasks = lockOpenEvent(tx, eventId);
            if (tasks.get(taskId) != TaskStatus.Blocked) {
                throw new IllegalStateException("Dependencies can be changed only while the task is Blocked");
            }
            checkPredecessors(tasks, predecessors);
            if (createsCycle(taskId, predecessors, taskDao.findDependencies(tx, eventId))) {
                throw new IllegalArgumentException("This change creates a cycle in the task tree");
            }

            taskDao.replaceDependencies(tx, taskId, predecessors);
            auditController.record(tx, userId, AuditController.CHANGE_DEPENDENCIES, AuditController.TASK, taskId);

            Task task = taskDao.lockTask(tx, taskId);
            if (allCompleted(tasks, predecessors)) {
                task.markReady();
                taskDao.save(tx, task);
                auditController.record(tx, userId, AuditController.PROMOTE_READY, AuditController.TASK, taskId);
            }
            result = task.getStatus();
            taskDao.commit(tx);
        } catch (RuntimeException e) {
            rollbackQuietly(tx, e);
            throw e;
        }
        broadcast.run();
        return result;
    }

    /**
     * True if taskId is reachable backwards from its new predecessors,
     * i.e. some predecessor already depends (directly or not) on taskId.
     */
    static boolean createsCycle(int taskId, Collection<Integer> newPredecessors,
                                List<TaskDependency> dependencies) {
        Map<Integer, List<Integer>> predecessorsOf = new HashMap<>();
        for (TaskDependency d : dependencies) {
            if (d.getSuccessorTaskId() != taskId) {   // the old edges of taskId are being replaced
                predecessorsOf.computeIfAbsent(d.getSuccessorTaskId(), k -> new ArrayList<>())
                        .add(d.getPredecessorTaskId());
            }
        }
        Deque<Integer> toVisit = new ArrayDeque<>(newPredecessors);
        Set<Integer> visited = new HashSet<>();
        while (!toVisit.isEmpty()) {
            int current = toVisit.pop();
            if (current == taskId) {
                return true;
            }
            if (visited.add(current)) {
                toVisit.addAll(predecessorsOf.getOrDefault(current, List.of()));
            }
        }
        return false;
    }

    // Locks the event's tasks, so two dispatchers cannot change the same tree together.
    private Map<Integer, TaskStatus> lockOpenEvent(Connection tx, int eventId) {
        if (eventDao.findById(eventId).getStatus() != EventStatus.Open) {
            throw new IllegalStateException("Event " + eventId + " is not open");
        }
        Map<Integer, TaskStatus> tasks = new HashMap<>();
        for (Task task : taskDao.findByEvent(tx, eventId)) {
            tasks.put(task.getId(), task.getStatus());
        }
        return tasks;
    }

    private static void checkPredecessors(Map<Integer, TaskStatus> tasks, Set<Integer> predecessors) {
        for (int id : predecessors) {
            TaskStatus status = tasks.get(id);
            if (status == null) {
                throw new IllegalArgumentException("Predecessor " + id + " is not a task of this event");
            }
            if (status == TaskStatus.Cancelled) {
                throw new IllegalArgumentException("Predecessor " + id + " is cancelled");
            }
        }
    }

    private static boolean allCompleted(Map<Integer, TaskStatus> tasks, Set<Integer> predecessors) {
        return predecessors.stream().allMatch(id -> tasks.get(id) == TaskStatus.Completed);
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
