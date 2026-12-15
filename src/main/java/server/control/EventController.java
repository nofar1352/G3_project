package server.control;

import common.entity.Event;
import common.entity.EventStatus;
import common.entity.EventType;
import common.entity.Task;
import common.entity.TaskStatus;
import common.entity.UserRole;

import server.dao.EventDao;
import server.dao.TaskDao;
import server.dao.ResourceDao;
import server.dao.AuditLogDao;
import server.dao.UserAccountDao;

import java.sql.Connection;
import java.time.LocalDateTime;
import java.util.Objects;
import java.util.List;

public class EventController {

    private final EventDao eventDao;
    private final TaskDao taskDao;
    private final SettlementController settlementController;

    // NEW
    private final ResourceDao resourceDao;
    private final AuditController auditController;
    private final UserAccountDao userAccountDao;

    public EventController(Connection connection) {

        Objects.requireNonNull(connection);

        this.eventDao = new EventDao(connection);
        this.taskDao = new TaskDao(connection);
        this.userAccountDao = new UserAccountDao(connection);

        this.settlementController =
                new SettlementController(eventDao);

        // NEW
        this.resourceDao = new ResourceDao(connection);

        this.auditController = new AuditController(
                new AuditLogDao(connection),
                id -> false
        );
    }

    public Event openEvent(int userId, String name,
                           EventType type, String location) {

        return openEvent(userId, name, type, location, null, null);
    }

    // Coordinates are optional, but allocation by distance needs them.
    public Event openEvent(int userId, String name,
                           EventType type, String location,
                           Double latitude, Double longitude) {

        if ((latitude == null) != (longitude == null)
                || latitude != null && !(Math.abs(latitude) <= 90
                && Math.abs(longitude) <= 180)) {

            throw new IllegalArgumentException(
                    "Enter both a valid latitude and longitude, or neither");
        }


        if (userId <= 0 || name == null || name.isBlank()
                || type == null || location == null
                || location.isBlank()) {

            throw new IllegalArgumentException(
                    "Invalid event details");
        }

        Event event = new Event(
                0,
                name,
                type,
                location,
                LocalDateTime.now(),
                null,
                null,
                EventStatus.Open
        );

        Connection tx = taskDao.begin();

        try {

            Event opened = eventDao.insert(event);

            if (latitude != null) {
                eventDao.saveCoordinates(
                        opened.getId(), latitude, longitude);
            }

            auditController.record(tx, userId,
                    AuditController.OPEN,
                    AuditController.EVENT, opened.getId());

            taskDao.commit(tx);
            return opened;

        } catch (RuntimeException e) {

            taskDao.rollback(tx);
            throw e;
        }
    }

    public void cancelEvent(int userId, int eventId) {

        if (userId <= 0 || eventId <= 0) {

            throw new IllegalArgumentException(
                    "Invalid user or event ID");
        }

        Connection tx = taskDao.begin();

        try {

            Event event = eventDao.findById(eventId);

            if (event.getStatus() != EventStatus.Open) {

                throw new IllegalStateException(
                        "Event is not open");
            }

            // NEW: Find all unfinished tasks.
            List<Task> tasks =
                    taskDao.findUnfinishedByEvent(tx, eventId);

            // NEW: Cancel tasks and release resources.
            for (Task task : tasks) {

                if (task.getStatus() == TaskStatus.Active) {

                    resourceDao.releaseAll(
                            tx, task.getId());
                }

                task.cancel();

                taskDao.save(tx, task);

                auditController.record(
                        tx,
                        userId,
                        AuditController.CANCEL,
                        AuditController.TASK,
                        task.getId()
                );
            }

            // Verify that no unfinished tasks remain.
            if (!eventDao.allTasksFinal(eventId)) {

                throw new IllegalStateException(
                        "Event contains unfinished tasks");
            }

            event.cancel();

            eventDao.save(event);

            auditController.record(tx, userId,
                    AuditController.CANCEL,
                    AuditController.EVENT, eventId);

            taskDao.commit(tx);

        } catch (RuntimeException e) {

            taskDao.rollback(tx);
            throw e;
        }
    }

    public boolean closeEvent(int userId, int eventId) {

        if (userId <= 0 || eventId <= 0) {

            throw new IllegalArgumentException(
                    "Invalid user or event ID");
        }

        Connection tx = taskDao.begin();

        try {

            Event event = eventDao.findById(eventId);

            if (event.getStatus() != EventStatus.Open
                    || !eventDao.allTasksFinal(eventId)) {

                taskDao.rollback(tx);
                return false;
            }

            settlementController.settle(eventId);

            event.close();

            eventDao.save(event);

            auditController.record(tx, userId,
                    AuditController.SETTLE,
                    AuditController.EVENT, eventId);

            auditController.record(tx, userId,
                    AuditController.CLOSE,
                    AuditController.EVENT, eventId);

            taskDao.commit(tx);

            return true;

        } catch (RuntimeException e) {

            taskDao.rollback(tx);
            throw e;
        }
    }

    // The Dispatcher and the Administrator see every event.
    // A Field Commander or crew member sees only events with a task they were assigned to.
    public String viewStatus(int userId, UserRole role, int eventId) {

        boolean allowed = switch (role) {
            case Dispatcher, Administrator -> true;
            case FieldCommander, FieldCrewMember -> {
                Integer crewMemberId = userAccountDao.findCrewMemberId(userId);
                yield crewMemberId != null
                        && findEventsByCrewMember(crewMemberId).contains(eventId);
            }
            default -> false;
        };

        if (!allowed) {
            throw new SecurityException(
                    "You are not assigned to event " + eventId);
        }

        return getStatus(eventId);
    }

    public String getStatus(int eventId) {

        return eventDao.getDetails(eventId)
                + "Event status: " + eventDao.getStatus(eventId)
                + "\n\nProgress: "
                + String.format("%.1f", eventDao.getProgress(eventId))
                + "%\n\nTasks:\n"
                + eventDao.getTaskDetails(eventId)
                + "\nTask dependencies:\n"
                + eventDao.getTaskDependencies(eventId);
    }
    public List<Integer> findEventsByCommander(int commanderId) {

        if (commanderId <= 0) {
            throw new IllegalArgumentException(
                    "Invalid commander ID");
        }

        return eventDao.findEventsByCommander(commanderId);
    }

    // Events in which this crew member was assigned to a task.
    public List<Integer> findEventsByCrewMember(int crewMemberId) {

        return eventDao.findEventsByCrewMember(crewMemberId);
    }
}
