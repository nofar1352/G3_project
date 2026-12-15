package common.protocol;

import common.entity.ResourceStatus;
import common.entity.UserRole;
import common.entity.EventType;

import java.io.Serializable;
import java.util.List;
import java.math.BigDecimal;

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
    RESERVE_PACKAGE,
    ALLOCATE_PACKAGE,

    // ---- Task completion and cancellation ----

    COMPLETE_TASK,
    COUNT_CANCELLATION,
    CANCEL_TASK,

    // ---- Audit log ----

    GET_AUDIT_LOG,

    // ---- Administration and reports ----

    VIEW_UTILIZATION_REPORT,
    LIST_ACCOUNTS,
    GENERATE_SLA_REPORT,
    VIEW_SLA_REPORT,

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
    UPDATE_EQUIPMENT,
    UPDATE_USAGE,
    GET_USAGE_BY_TASK,

    // ---- Event management ----

    OPEN_EVENT,
    CANCEL_EVENT,
    CLOSE_EVENT,
    GET_EVENTS_BY_COMMANDER,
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

    public record AccountSummary(
            int id,
            String username,
            UserRole role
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
            String location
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
}