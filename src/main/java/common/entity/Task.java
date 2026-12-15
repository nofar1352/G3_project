package common.entity;

import java.time.*;
import java.util.*;

public class Task {
    private int id;
    private String name;
    private Duration estimatedDuration;
    private TaskStatus status;
    private int version;
    private LocalDateTime startedAt;
    private LocalDateTime completedAt;
    private ResourcePackage resourcePackage;

    public Task(int id, String name, Duration estimatedDuration,
                TaskStatus status, int version,
                LocalDateTime startedAt, LocalDateTime completedAt) {
        this.id = id;
        this.name = Objects.requireNonNull(name, "name");
        setEstimatedDuration(estimatedDuration);
        this.status = Objects.requireNonNull(status, "status");
        this.version = version;
        this.startedAt = startedAt;
        this.completedAt = completedAt;
    }

    public int getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public void setName(String value) {
        this.name = Objects.requireNonNull(value, "name");
    }

    public Duration getEstimatedDuration() {
        return estimatedDuration;
    }

    public void setEstimatedDuration(Duration value) {
        if (Objects.requireNonNull(value).isNegative() || value.isZero()) {
            throw new IllegalArgumentException("Duration must be positive");
        }
        this.estimatedDuration = value;
    }

    public TaskStatus getStatus() {
        return status;
    }

    public int getVersion() {
        return version;
    }

    public void setVersion(int value) {
        this.version = value;
    }

    public LocalDateTime getStartedAt() {
        return startedAt;
    }

    public LocalDateTime getCompletedAt() {
        return completedAt;
    }

    public ResourcePackage getResourcePackage() {
        return resourcePackage;
    }

    public void setResourcePackage(ResourcePackage value) {
        if (value != null && value.getTaskId() != id) {
            throw new IllegalArgumentException("Package belongs to another task");
        }
        resourcePackage = value;
    }

    // Ready -> Active
    public void activate() {
        require(TaskStatus.Ready);
        status = TaskStatus.Active;
        startedAt = LocalDateTime.now();
    }

    // Active -> Completed
    public void complete() {
        require(TaskStatus.Active);
        status = TaskStatus.Completed;
        completedAt = LocalDateTime.now();
    }

    // Any state that is not final -> Cancelled
    public void cancel() {
        if (isTerminal()) {
            throw new IllegalStateException("Terminal task");
        }
        status = TaskStatus.Cancelled;
    }

    // Blocked -> Ready
    public void markReady() {
        require(TaskStatus.Blocked);
        status = TaskStatus.Ready;
    }

    public boolean isTerminal() {
        return status == TaskStatus.Completed || status == TaskStatus.Cancelled;
    }

    private void require(TaskStatus expected) {
        if (status != expected) {
            throw new IllegalStateException("Expected " + expected);
        }
    }
}
