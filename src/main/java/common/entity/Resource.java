package common.entity;

import java.io.Serializable;
import java.util.Objects;

public abstract class Resource implements Serializable {

    private final int id;
    private final int currentStationId;
    private final ResourceStatus status;
    private final int version;

    protected Resource(int id, int currentStationId, ResourceStatus status, int version) {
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

    public ResourceStatus getStatus() {
        return status;
    }

    public int getVersion() {
        return version;
    }
}
