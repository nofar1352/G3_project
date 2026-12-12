package common.protocol;

import java.io.Serializable;
import java.util.List;

/**
 * Shared client-server protocol for CrisisSync over braude-ocsf-plus.
 *
 * Every message is a MessageEnvelope whose action is one of these constants.
 * The logged-in user's id is NOT sent inside requests: the server keeps it on
 * the connection after LOGIN, so a client cannot pretend to be another user.
 *
 * Payload per action is written next to each constant (request -> OK response).
 */
public enum Messages {

    // ---- Session ----
    LOGIN,                      // LoginRequest -> Integer userId
    LOGOUT,                     // null -> null

    // ---- Reservation (Dispatcher) ----
    GET_AVAILABLE_RESOURCES,    // null -> ArrayList<Integer> resource ids
    RESERVE_PACKAGE,            // ReserveRequest -> Boolean
    ALLOCATE_PACKAGE,           // AllocateRequest -> Boolean

    // ---- Task completion and cancellation ----
    COMPLETE_TASK,              // Integer taskId -> null   (Field Commander)
    COUNT_CANCELLATION,         // Integer taskId -> Integer affected tasks (Dispatcher)
    CANCEL_TASK,                // Integer taskId -> Integer cancelled tasks (Dispatcher)

    VIEW_UTILIZATION_REPORT,
    LIST_ACCOUNTS,
    GENERATE_SLA_REPORT, // YearMonth -> MonthlySlaReport
    VIEW_SLA_REPORT, // YearMonth -> MonthlySlaReport

    // ---- Audit log (Administrator) ----
    GET_AUDIT_LOG,              // Integer limit -> ArrayList<AuditLogEntry>

    // ---- Server pushes (no request; sent to all clients) ----
    TASKS_UPDATED,              // null: tasks changed, clients should refresh
    RESOURCES_UPDATED;          // null: resources changed, clients should refresh

    // ---- Request payloads ----

    public record AccountSummary(int id, String username, common.entity.UserRole role) implements Serializable {}

    public record LoginRequest(String username, String password) implements Serializable {
        private static final long serialVersionUID = 1L;
    }

    public record ReserveRequest(int taskId, List<Integer> resourceIds) implements Serializable {
        private static final long serialVersionUID = 1L;

        public ReserveRequest {
            resourceIds = List.copyOf(resourceIds); // immutable and serializable
        }
    }

    public record AllocateRequest(int taskId, String criterion) implements Serializable {
        private static final long serialVersionUID = 1L;
    }
}
