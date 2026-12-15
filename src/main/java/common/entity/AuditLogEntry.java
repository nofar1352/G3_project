package common.entity;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * One row of the audit_logs table: who did what, to which entity, and when.
 * Serializable so the server can send entries to the client over OCSF.
 */
public class AuditLogEntry implements Serializable {

    private static final long serialVersionUID = 1L;

    private final LocalDateTime timestamp;  // when
    private final int userId;               // who
    private final String action;            // what (COMPLETE, CANCEL, RESERVE...)
    private final String entityType;        // on which kind of entity (Task / Resource)
    private final int entityId;             // on which one

    public AuditLogEntry(LocalDateTime timestamp, int userId,
                         String action, String entityType, int entityId) {
        this.timestamp = timestamp;
        this.userId = userId;
        this.action = action;
        this.entityType = entityType;
        this.entityId = entityId;
    }

    public LocalDateTime getTimestamp() {
        return timestamp;
    }

    public int getUserId() {
        return userId;
    }

    public String getAction() {
        return action;
    }

    public String getEntityType() {
        return entityType;
    }

    public int getEntityId() {
        return entityId;
    }

    @Override
    public String toString() {
        return timestamp + " | user " + userId + " | " + action
                + " | " + entityType + " " + entityId;
    }
}
