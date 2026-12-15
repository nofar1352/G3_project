package server.control;

import common.entity.UserRole;
import common.protocol.Messages.EventFilter;
import common.protocol.Messages.EventHistory;
import common.protocol.Messages.EventSummary;
import server.dao.HistoryDao;

import java.util.List;
import java.util.Objects;

/** Event list with filters, and the read-only history of one event. */
public class HistoryController {

    private final HistoryDao historyDao;

    public HistoryController(HistoryDao historyDao) {
        this.historyDao = Objects.requireNonNull(historyDao);
    }

    // The Dispatcher needs the list to choose an event, the Administrator for history.
    public List<EventSummary> listEvents(UserRole role, EventFilter filter) {
        if (role != UserRole.Administrator && role != UserRole.Dispatcher) {
            throw new SecurityException("Not authorized to list events");
        }
        if (filter.from() != null && filter.to() != null && filter.from().isAfter(filter.to())) {
            throw new IllegalArgumentException("The start date is after the end date");
        }
        return historyDao.findEvents(filter);
    }

    public EventHistory getHistory(UserRole role, int eventId) {
        if (role != UserRole.Administrator) {
            throw new SecurityException("Only the System Administrator may view event history");
        }
        EventSummary event = historyDao.findEvent(eventId);
        if (event == null) {
            throw new IllegalArgumentException("Event " + eventId + " not found");
        }
        return new EventHistory(event, historyDao.findTasks(eventId),
                historyDao.findSettlement(eventId), historyDao.findTimeline(eventId));
    }
}
