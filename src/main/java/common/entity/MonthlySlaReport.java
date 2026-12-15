package common.entity;

import java.io.Serializable;
import java.time.YearMonth;
import java.util.Map;

/** Average hours from opening an event until its last task was completed, by event type. */
public record MonthlySlaReport(YearMonth month, Map<EventType, Double> averageDurations)
        implements Serializable {

    public MonthlySlaReport {
        averageDurations = Map.copyOf(averageDurations);
    }
}
