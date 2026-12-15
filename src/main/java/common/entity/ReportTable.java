package common.entity;

import java.io.Serializable;
import java.time.YearMonth;
import java.util.List;

/** Result of any monthly report: one value per row, shown as a table and a chart. */
public record ReportTable(String name, YearMonth month, String unit, List<Row> rows) implements Serializable {

    /** group: rows of one group are drawn as one chart series. */
    public record Row(String group, String label, double value) implements Serializable {
    }

    public ReportTable {
        rows = List.copyOf(rows);
    }
}
