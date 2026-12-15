package server.control;

import common.entity.ReportTable;
import common.entity.UtilizationReport;
import server.dao.ReportDao;

import java.sql.SQLException;
import java.time.YearMonth;
import java.util.List;
import java.util.TreeMap;
import java.util.stream.Collectors;

/** Average share of the month in which resources were reserved, by equipment type and crew role. */
public class UtilizationMonthlyReport extends MonthlyReport {

    public UtilizationMonthlyReport() {
        super("Resource Utilization", "% of the month reserved");
    }

    @Override
    protected List<ReportTable.Row> calculateRows(ReportDao dao, YearMonth month) throws SQLException {
        return dao.calculateUtilization(month).lines().stream()
                .collect(Collectors.groupingBy(UtilizationReport.Line::type, TreeMap::new, Collectors.toList()))
                .entrySet().stream()
                .map(type -> new ReportTable.Row(
                        type.getValue().getFirst().equipment() ? "Equipment" : "Crew",
                        type.getKey(),
                        type.getValue().stream().mapToDouble(UtilizationReport.Line::percent).average().orElse(0)))
                .toList();
    }
}
