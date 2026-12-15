package common.protocol;

import common.entity.ResourceStatus;
import common.entity.UserRole;
import common.entity.EventStatus;
import common.entity.EventType;

import java.io.Serializable;
import java.util.List;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Shared client-server protocol for CrisisSync
 * over braude-ocsf-plus.
 *
 * The logged-in user's ID is stored on the server
 * connection after LOGIN.
 */
public enum Messages {

    // ---- Session ----

    LOGIN,
    LOGOUT,

    // ---- Reservation ----

    GET_AVAILABLE_RESOURCES,
    GET_AVAILABLE_DETAILS,
    RESERVE_PACKAGE,
    ALLOCATE_PACKAGE,
    REPLACE_RESOURCE,

    // ---- Task tree planning ----

    CREATE_TASK,
    CHANGE_DEPENDENCIES,

    // ---- Task completion and cancellation ----

    COMPLETE_TASK,
    COUNT_CANCELLATION,
    CANCEL_TASK,

    // ---- Audit log ----

    GET_AUDIT_LOG,

    // ---- Administration and reports ----

    LIST_REPORTS,
    VIEW_REPORT,
    LIST_ACCOUNTS,
    SAVE_ACCOUNT,
    LOAD_INITIAL_DATA,
    LIST_EVENTS,
    GET_EVENT_HISTORY,

    // ---- Server pushes ----

    TASKS_UPDATED,
    RESOURCES_UPDATED,
    EQUIPMENT_FAILURE,

    // ---- Resource management ----

    UPDATE_RESOURCE_STATUS,
    MOVE_EQUIPMENT,
    START_SHIFT,
    REPORT_FAILURE,
    GET_ALL_EQUIPMENT,
    GET_ALL_CREW,
    UPDATE_CREW_AVAILABILITY,
    UPDATE_EQUIPMENT,
    UPDATE_USAGE,
    GET_USAGE_BY_TASK,

    // ---- Event management ----

    OPEN_EVENT,
    CANCEL_EVENT,
    CLOSE_EVENT,
    GET_EVENTS_BY_COMMANDER,
    GET_MY_EVENTS,
    GET_EVENT_STATUS;

    // ---- Request and response payloads ----

    public record LoginRequest(
            String username,
            String password
    ) implements Serializable {

        private static final long serialVersionUID = 1L;
    }

    public record LoginResponse(
            int userId,
            UserRole role
    ) implements Serializable {}

    public record ReportRequest(
            String name,
            java.time.YearMonth month
    ) implements Serializable {}

    public record AccountSummary(
            int id,
            String username,
            UserRole role,
            Integer crewMemberId
    ) implements Serializable {}

    public record ReserveRequest(
            int taskId,
            List<Integer> resourceIds
    ) implements Serializable {

        private static final long serialVersionUID = 1L;

        public ReserveRequest {
            resourceIds = List.copyOf(resourceIds);
        }
    }

    public record AllocateRequest(
            int taskId,
            String criterion
    ) implements Serializable {

        private static final long serialVersionUID = 1L;
    }

    public record UpdateStatusRequest(
            int id,
            ResourceStatus status
    ) implements Serializable {}

    public record MoveEquipmentRequest(
            int id,
            int stationId
    ) implements Serializable {}

    public record StartShiftRequest(
            int id,
            boolean available
    ) implements Serializable {}

    public record OpenEventRequest(
            String name,
            EventType type,
            String location,
            Double latitude,
            Double longitude
    ) implements Serializable {}

    public record UpdateEquipmentRequest(
            int id,
            ResourceStatus status,
            int stationId,
            int expectedVersion
    ) implements Serializable {}

    public record EquipmentFailureNotification(
            int taskId,
            int equipmentId
    ) implements Serializable {}

    public record UpdateUsageRequest(
            int taskId,
            int usageId,
            BigDecimal usageHours,
            BigDecimal consumableCost
    ) implements Serializable {}

    public record ReplaceRequest(
            int taskId,
            int failedResourceId,
            int replacementId
    ) implements Serializable {}

    public record CreateTaskRequest(
            int eventId,
            String name,
            int estimatedMinutes,
            List<String> requirements,
            List<Integer> predecessorIds
    ) implements Serializable {
        public CreateTaskRequest {
            requirements = List.copyOf(requirements);
            predecessorIds = List.copyOf(predecessorIds);
        }
    }

    public record DependenciesRequest(
            int taskId,
            List<Integer> predecessorIds
    ) implements Serializable {
        public DependenciesRequest {
            predecessorIds = List.copyOf(predecessorIds);
        }
    }

    // id null: create. password null or blank: keep the current one.
    public record AccountRequest(
            Integer id,
            String username,
            String password,
            UserRole role,
            Integer crewMemberId
    ) implements Serializable {}

    // A null field means "any".
    public record EventFilter(
            LocalDate from,
            LocalDate to,
            EventType type,
            EventStatus status
    ) implements Serializable {}

    public record EventSummary(
            int id,
            String name,
            EventType type,
            String location,
            LocalDateTime openedAt,
            LocalDateTime endedAt,
            EventStatus status
    ) implements Serializable {}

    // settlement is null when the event was not settled.
    public record EventHistory(
            EventSummary event,
            List<String> tasks,
            String settlement,
            List<String> timeline
    ) implements Serializable {
        public EventHistory {
            tasks = List.copyOf(tasks);
            timeline = List.copyOf(timeline);
        }
    }
}
