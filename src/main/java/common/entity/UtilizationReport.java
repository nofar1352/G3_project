package common.entity;

import java.io.Serializable;
import java.time.YearMonth;
import java.util.List;

/** The share of one month in which each resource was reserved, in percent. */
public record UtilizationReport(YearMonth month, List<Line> lines) implements Serializable {

    /** type: an EquipmentType name or a CrewRole name. */
    public record Line(int resourceId, boolean equipment, String type, double percent) implements Serializable {
    }

    public UtilizationReport {
        lines = List.copyOf(lines);
    }
}
