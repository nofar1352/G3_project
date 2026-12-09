package common.entity;

import java.time.*;
import java.util.*;

public class Equipment extends Resource {
    private EquipmentType equipmentType;
    private double engineHours;

    public Equipment(int id, int currentStationId, ResourceStatus status, int version, EquipmentType equipmentType, double engineHours) {
        super(id, currentStationId, status, version);
        this.equipmentType = Objects.requireNonNull(equipmentType, "equipmentType");
        setEngineHours(engineHours);
    }
    public EquipmentType getEquipmentType() { return equipmentType; }
    public void setEquipmentType(EquipmentType value) { this.equipmentType = Objects.requireNonNull(value, "equipmentType"); }
    public double getEngineHours() { return engineHours; }
    public void setEngineHours(double value) { if (!Double.isFinite(value) || value < 0) throw new IllegalArgumentException("Invalid engine hours"); this.engineHours = value; }
    
}
