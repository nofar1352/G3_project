package common.entity;

import java.time.*;
import java.util.*;

public class Event {
    private int id;
    private String name;
    private EventType type;
    private String location;
    private LocalDateTime openedAt;
    private LocalDateTime closedAt;
    private LocalDateTime cancelledAt;
    private EventStatus status;
    private List<Task> tasks = new ArrayList<>();

    public Event(int id, String name, EventType type, String location,
                 LocalDateTime openedAt, LocalDateTime closedAt,
                 LocalDateTime cancelledAt, EventStatus status) {
        this.id = id;
        this.name = Objects.requireNonNull(name, "name");
        this.type = Objects.requireNonNull(type, "type");
        this.location = Objects.requireNonNull(location, "location");
        this.openedAt = Objects.requireNonNull(openedAt, "openedAt");
        this.closedAt = closedAt;
        this.cancelledAt = cancelledAt;
        this.status = Objects.requireNonNull(status, "status");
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

    public EventType getType() {
        return type;
    }

    public void setType(EventType value) {
        this.type = Objects.requireNonNull(value, "type");
    }

    public String getLocation() {
        return location;
    }

    public void setLocation(String value) {
        this.location = Objects.requireNonNull(value, "location");
    }

    public LocalDateTime getOpenedAt() {
        return openedAt;
    }

    public void setOpenedAt(LocalDateTime value) {
        this.openedAt = Objects.requireNonNull(value, "openedAt");
    }

    public LocalDateTime getClosedAt() {
        return closedAt;
    }

    public LocalDateTime getCancelledAt() {
        return cancelledAt;
    }

    public EventStatus getStatus() {
        return status;
    }

    public List<Task> getTasks() {
        return Collections.unmodifiableList(tasks);
    }

    public void setTasks(List<Task> tasks) {
        this.tasks = new ArrayList<>(List.copyOf(tasks));
    }

    public boolean allTasksFinal() {
        return tasks.stream().allMatch(Task::isTerminal);
    }

    public void cancel() {
        if (status != EventStatus.Open || !allTasksFinal()) {
            throw new IllegalStateException("Event cannot be cancelled");
        }
        status = EventStatus.Cancelled;
        cancelledAt = LocalDateTime.now();
    }

    public void close() {
        if (status != EventStatus.Open || !allTasksFinal()) {
            throw new IllegalStateException("Event cannot be closed");
        }
        status = EventStatus.Closed;
        closedAt = LocalDateTime.now();
    }
}
