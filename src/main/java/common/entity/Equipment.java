package common.entity;

import java.time.LocalDateTime;
import java.util.Objects;

/** One row of the table Equipment. */
public class Equipment extends Resource {

    private final EquipmentType equipmentType;
    private final int engineHours;
    private final LocalDateTime lastStatusUpdate;

    public Equipment(int id,
                     int currentStationId,
                     ResourceStatus status,
                     int version,
                     EquipmentType equipmentType,
                     int engineHours,
                     LocalDateTime lastStatusUpdate) {
        super(id, currentStationId, status, version);
        this.equipmentType = Objects.requireNonNull(equipmentType, "equipmentType");
        this.engineHours = engineHours;
        this.lastStatusUpdate = Objects.requireNonNull(lastStatusUpdate, "lastStatusUpdate");
    }

    public EquipmentType getEquipmentType() {
        return equipmentType;
    }

    public int getEngineHours() {
        return engineHours;
    }

    public LocalDateTime getLastStatusUpdate() {
        return lastStatusUpdate;
    }
}
