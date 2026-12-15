package client.control;

import common.protocol.Messages.EventSummary;

/** One event for a screen: plain values only, so the boundary does not use entities. */
public record EventRow(int id, String name, String type, String location,
                       String opened, String ended, String status) {

    static EventRow of(EventSummary event) {
        return new EventRow(event.id(), event.name(), event.type().name(), event.location(),
                event.openedAt().withNano(0).toString().replace('T', ' '),
                event.endedAt() == null ? "-" : event.endedAt().withNano(0).toString().replace('T', ' '),
                event.status().name());
    }

    // Shown in selection lists.
    @Override
    public String toString() {
        return id + " | " + name + " | " + type;
    }
}
