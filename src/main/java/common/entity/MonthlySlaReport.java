package common.entity;
import java.io.Serializable;
import java.time.YearMonth;
import java.util.Map;
public record MonthlySlaReport(YearMonth month, Map<EventType, Double> averageDurations) implements Serializable {
    public MonthlySlaReport { averageDurations = Map.copyOf(averageDurations); }
}
