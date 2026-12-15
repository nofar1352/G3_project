package server.control;

import common.entity.MonthlySlaReport;
import common.entity.ReportTable;
import server.dao.ReportDao;

import java.sql.SQLException;
import java.time.YearMonth;
import java.util.List;

/** Average time from opening an event until its last task was completed, by event type. */
public class SlaMonthlyReport extends MonthlyReport {

    public SlaMonthlyReport() {
        super("SLA", "hours on average");
    }

    @Override
    protected List<ReportTable.Row> calculateRows(ReportDao dao, YearMonth month) throws SQLException {
        return rows(dao.calculate(month));
    }

    // SLA reports have their own table.
    @Override
    protected List<ReportTable.Row> findSaved(ReportDao dao, YearMonth month) throws SQLException {
        MonthlySlaReport saved = dao.findByMonth(month);
        return saved == null ? null : rows(saved);
    }

    @Override
    protected void save(ReportDao dao, YearMonth month, List<ReportTable.Row> rows) throws SQLException {
        dao.saveIfAbsent(dao.calculate(month));
    }

    private static List<ReportTable.Row> rows(MonthlySlaReport report) {
        return report.averageDurations().entrySet().stream()
                .map(entry -> new ReportTable.Row("Events", entry.getKey().name(), entry.getValue()))
                .sorted(java.util.Comparator.comparing(ReportTable.Row::label))
                .toList();
    }
}
