package client.control;

/**
 * One equipment line as the Logistics screen shows it.
 * Built by ResourceClientController, so the boundary never uses an entity (ECB).
 */
public record EquipmentRow(
        int id,
        String type,
        int stationId,
        String status,
        double engineHours,
        int version,
        String lastUpdate) {
}
