package server.dao;

import common.entity.*;
import java.sql.*;
import java.time.*;
import java.util.*;

public class TaskDao {

    private final Connection connection;

    public TaskDao(Connection connection) {
        this.connection = Objects.requireNonNull(connection);
    }

    private Task read(ResultSet r) throws SQLException {
        return new Task(
                r.getInt("id"),
                r.getString("name"),
                Duration.ofSeconds(r.getLong("estimatedDuration")),
                TaskStatus.valueOf(r.getString("status")),
                r.getInt("version"),
                r.getObject("startedAt", LocalDateTime.class),
                r.getObject("completedAt", LocalDateTime.class)
        );
    }

    public Task findById(int taskId) {

        try (PreparedStatement p = connection.prepareStatement(
                "SELECT * FROM tasks WHERE id=?")) {

            p.setInt(1, taskId);

            Task task;

            try (ResultSet r = p.executeQuery()) {
                if (!r.next()) return null;
                task = read(r);
            }

            try (PreparedStatement q = connection.prepareStatement(
                    "SELECT j.requirement FROM resource_packages p " +
                            "JOIN JSON_TABLE(p.requirements, '$[*]' " +
                            "COLUMNS(requirement VARCHAR(100) PATH '$')) j " +
                            "WHERE p.taskId=?")) {

                q.setInt(1, taskId);

                List<String> requirements = new ArrayList<>();

                try (ResultSet r = q.executeQuery()) {
                    while (r.next()) {
                        requirements.add(r.getString(1));
                    }
                }

                if (!requirements.isEmpty()) {
                    task.setResourcePackage(
                            new ResourcePackage(taskId, requirements));
                }
            }

            return task;

        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
    }

    public Task lockTask(Connection tx, int taskId) {

        try (PreparedStatement p = tx.prepareStatement(
                "SELECT * FROM tasks WHERE id=? FOR UPDATE")) {

            p.setInt(1, taskId);

            Task task;

            try (ResultSet r = p.executeQuery()) {
                if (!r.next()) return null;
                task = read(r);
            }

            try (PreparedStatement q = tx.prepareStatement(
                    "SELECT j.requirement FROM resource_packages p " +
                            "JOIN JSON_TABLE(p.requirements, '$[*]' " +
                            "COLUMNS(requirement VARCHAR(100) PATH '$')) j " +
                            "WHERE p.taskId=?")) {

                q.setInt(1, taskId);

                List<String> requirements = new ArrayList<>();

                try (ResultSet r = q.executeQuery()) {
                    while (r.next()) {
                        requirements.add(r.getString(1));
                    }
                }

                if (!requirements.isEmpty()) {
                    task.setResourcePackage(
                            new ResourcePackage(taskId, requirements));
                }
            }

            return task;

        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
    }

    public void save(Connection tx, Task task) {

        try (PreparedStatement p = tx.prepareStatement(
                "UPDATE tasks SET name=?, estimatedDuration=?, " +
                        "status=?, startedAt=?, completedAt=?, " +
                        "version=version+1 WHERE id=? AND version=?")) {

            p.setString(1, task.getName());
            p.setLong(2, task.getEstimatedDuration().getSeconds());
            p.setString(3, task.getStatus().name());
            p.setObject(4, task.getStartedAt());
            p.setObject(5, task.getCompletedAt());
            p.setInt(6, task.getId());
            p.setInt(7, task.getVersion());

            if (p.executeUpdate() != 1) {
                throw new IllegalStateException(
                        "Task changed or missing");
            }

            task.setVersion(task.getVersion() + 1);

        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
    }

    public List<Task> findCascade(Connection tx, int taskId) {

        String sql =
                "WITH RECURSIVE affected(id) AS (" +
                        "SELECT id FROM tasks WHERE id=? UNION DISTINCT " +
                        "SELECT d.successorTaskId FROM task_dependencies d " +
                        "JOIN affected a ON d.predecessorTaskId=a.id) " +
                        "SELECT t.* FROM tasks t JOIN affected a ON t.id=a.id " +
                        "WHERE t.status NOT IN ('Completed','Cancelled') " +
                        "ORDER BY t.id FOR UPDATE";

        return query(tx, sql, taskId);
    }

    private List<Task> query(Connection tx, String sql, int id) {

        try (PreparedStatement p = tx.prepareStatement(sql)) {

            p.setInt(1, id);

            List<Task> list = new ArrayList<>();

            try (ResultSet r = p.executeQuery()) {
                while (r.next()) {
                    list.add(read(r));
                }
            }

            return list;

        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
    }

    public int countCascade(int taskId) {
        synchronized (connection) {
            return findCascade(connection, taskId).size();
        }
    }

    public List<Task> findDependents(Connection tx, int taskId) {

        return query(tx,
                "SELECT t.* FROM tasks t " +
                        "JOIN task_dependencies d " +
                        "ON t.id=d.successorTaskId " +
                        "WHERE d.predecessorTaskId=? " +
                        "ORDER BY t.id FOR UPDATE",
                taskId);
    }

    public boolean allPredecessorsCompleted(
            Connection tx, int taskId) {

        try (PreparedStatement p = tx.prepareStatement(
                "SELECT t.status FROM tasks t " +
                        "JOIN task_dependencies d " +
                        "ON t.id=d.predecessorTaskId " +
                        "WHERE d.successorTaskId=? FOR UPDATE")) {

            p.setInt(1, taskId);

            try (ResultSet r = p.executeQuery()) {

                while (r.next()) {
                    if (!"Completed".equals(r.getString(1))) {
                        return false;
                    }
                }

                return true;
            }

        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
    }

    public Integer findAssignedCommanderId(
            Connection tx, int taskId) {

        String sql =
                "SELECT c.id FROM task_resources tr " +
                        "JOIN crew_members c ON c.id=tr.resourceId " +
                        "WHERE tr.taskId=? " +
                        "AND c.crewRole='FieldCommander'";

        try (PreparedStatement p = tx.prepareStatement(sql)) {

            p.setInt(1, taskId);

            try (ResultSet r = p.executeQuery()) {
                return r.next() ? r.getInt(1) : null;
            }

        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
    }

    // NEW: Find and lock unfinished tasks of an event.
    public List<Task> findUnfinishedByEvent(
            Connection tx, int eventId) {

        String sql =
                "SELECT * FROM tasks " +
                        "WHERE eventId=? " +
                        "AND status NOT IN ('Completed','Cancelled') " +
                        "ORDER BY id FOR UPDATE";

        return query(tx, sql, eventId);
    }

    public Connection begin() {

        try {

            if (!connection.getAutoCommit()) {
                throw new IllegalStateException(
                        "Transaction already active");
            }

            connection.setAutoCommit(false);

            return connection;

        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
    }

    public void commit(Connection tx) {

        try {
            tx.commit();
            tx.setAutoCommit(true);

        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
    }

    public void rollback(Connection tx) {

        try {
            tx.rollback();
            tx.setAutoCommit(true);

        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
    }

    // ------------------------------------------------------------------
    // Task tree planning (TaskPlanningController)
    // ------------------------------------------------------------------

    // Returns the new task id. The last row is locked, so two dispatchers never get the same id.
    public int insert(Connection tx, int eventId, String name, Duration estimatedDuration,
                      TaskStatus status, List<String> requirements) {
        try (PreparedStatement last = tx.prepareStatement(
                "SELECT id FROM tasks ORDER BY id DESC LIMIT 1 FOR UPDATE");
             PreparedStatement task = tx.prepareStatement(
                     "INSERT INTO tasks (id, eventId, name, estimatedDuration, status) VALUES (?, ?, ?, ?, ?)");
             PreparedStatement pack = tx.prepareStatement(
                     "INSERT INTO resource_packages (taskId, requirements) VALUES (?, ?)")) {
            int taskId;
            try (ResultSet r = last.executeQuery()) {
                taskId = r.next() ? r.getInt(1) + 1 : 1;
            }
            task.setInt(1, taskId);
            task.setInt(2, eventId);
            task.setString(3, name);
            task.setLong(4, estimatedDuration.getSeconds());
            task.setString(5, status.name());
            task.executeUpdate();
            // Requirements are closed-list names (checked by ResourcePackage), so no escaping is needed.
            pack.setInt(1, taskId);
            pack.setString(2, "[\"" + String.join("\",\"", requirements) + "\"]");
            pack.executeUpdate();
            return taskId;
        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
    }

    public void replaceDependencies(Connection tx, int taskId, Collection<Integer> predecessorIds) {
        try (PreparedStatement delete = tx.prepareStatement(
                "DELETE FROM task_dependencies WHERE successorTaskId=?");
             PreparedStatement insert = tx.prepareStatement(
                     "INSERT INTO task_dependencies (predecessorTaskId, successorTaskId) VALUES (?, ?)")) {
            delete.setInt(1, taskId);
            delete.executeUpdate();
            for (int predecessorId : predecessorIds) {
                insert.setInt(1, predecessorId);
                insert.setInt(2, taskId);
                insert.executeUpdate();
            }
        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
    }

    // Null if there is no such task.
    public Integer findEventId(Connection tx, int taskId) {
        try (PreparedStatement p = tx.prepareStatement("SELECT eventId FROM tasks WHERE id=?")) {
            p.setInt(1, taskId);
            try (ResultSet r = p.executeQuery()) {
                return r.next() ? r.getInt(1) : null;
            }
        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
    }

    // Locks and returns all tasks of an event.
    public List<Task> findByEvent(Connection tx, int eventId) {
        return query(tx, "SELECT * FROM tasks WHERE eventId=? ORDER BY id FOR UPDATE", eventId);
    }

    // FOR UPDATE: reads the latest committed rows, not an old snapshot.
    public List<TaskDependency> findDependencies(Connection tx, int eventId) {
        try (PreparedStatement p = tx.prepareStatement(
                "SELECT d.predecessorTaskId, d.successorTaskId FROM task_dependencies d "
                        + "JOIN tasks t ON t.id=d.successorTaskId WHERE t.eventId=? FOR UPDATE")) {
            p.setInt(1, eventId);
            List<TaskDependency> list = new ArrayList<>();
            try (ResultSet r = p.executeQuery()) {
                while (r.next()) {
                    list.add(new TaskDependency(r.getInt(1), r.getInt(2)));
                }
            }
            return list;
        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
    }
}
