package common.entity;

import java.io.Serializable;
import java.time.*;
import java.util.*;

public abstract class Resource implements Serializable {

    private int id;
    private int currentStationId;

    // Operational and reservation status of the resource.
    private ResourceStatus status;

    private int version;

    public Resource(int id, int currentStationId,
                    ResourceStatus status, int version) {
        this.id = id;
        this.currentStationId = currentStationId;
        this.status = Objects.requireNonNull(status, "status");
        this.version = version;
    }

    public int getId() {
        return id;
    }

    public int getCurrentStationId() {
        return currentStationId;
    }

    public void setCurrentStationId(int value) {
        this.currentStationId = value;
    }

    public ResourceStatus getStatus() {
        return status;
    }

    public void setStatus(ResourceStatus value) {
        this.status = Objects.requireNonNull(value, "status");
    }

    public int getVersion() {
        return version;
    }

    public void setVersion(int value) {
        this.version = value;
    }

    public boolean isAvailable() {
        return status == ResourceStatus.Available;
    }
}