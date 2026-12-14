package common.entity;

import java.time.*;
import java.util.*;

public class Equipment extends Resource {

    private EquipmentType equipmentType;
    private double engineHours;

    private LocalDateTime lastStatusUpdate;

    // Original constructor
    public Equipment(int id,
                     int currentStationId,
                     ResourceStatus status,
                     int version,
                     EquipmentType equipmentType,
                     double engineHours) {

        this(id, currentStationId, status, version,
                equipmentType, engineHours, null);
    }

    // New constructor with last status update
    public Equipment(int id,
                     int currentStationId,
                     ResourceStatus status,
                     int version,
                     EquipmentType equipmentType,
                     double engineHours,
                     LocalDateTime lastStatusUpdate) {

        super(id, currentStationId, status, version);

        this.equipmentType =
                Objects.requireNonNull(
                        equipmentType, "equipmentType");

        setEngineHours(engineHours);

        this.lastStatusUpdate = lastStatusUpdate;
    }

    public EquipmentType getEquipmentType() {

        return equipmentType;
    }

    public void setEquipmentType(EquipmentType value) {

        this.equipmentType =
                Objects.requireNonNull(value, "equipmentType");
    }

    public double getEngineHours() {

        return engineHours;
    }

    public void setEngineHours(double value) {

        if (!Double.isFinite(value) || value < 0) {

            throw new IllegalArgumentException(
                    "Invalid engine hours");
        }

        this.engineHours = value;
    }

    public LocalDateTime getLastStatusUpdate() {

        return lastStatusUpdate;
    }
}