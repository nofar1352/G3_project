package client.control;

/**
 * One equipment line as the screen shows it.
 * Built by ResourceClientController, so the boundary never uses an entity (ECB).
 */
public record EquipmentRow(
        int id,
        String type,
        int stationId,
        String status,
        int engineHours,
        int version,
        String lastUpdate) {
}
