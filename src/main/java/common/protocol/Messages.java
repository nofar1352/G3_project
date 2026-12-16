package common.protocol;

import common.entity.ResourceStatus;

import java.io.Serializable;

/** Shared client-server protocol, sent over OCSF. */
public enum Messages {

    LOGIN,
    GET_ALL_EQUIPMENT,
    UPDATE_EQUIPMENT,

    // Pushed by the server to all clients after a successful update.
    RESOURCES_UPDATED;

    public record LoginRequest(
            String username,
            String password
    ) implements Serializable {
    }

    // expectedVersion: the version the client saw in its table (optimistic locking).
    public record UpdateEquipmentRequest(
            int id,
            ResourceStatus status,
            int stationId,
            int expectedVersion
    ) implements Serializable {
    }
}
