package server.control;

import common.entity.ReportTable;
import server.dao.ReportDao;

import java.sql.SQLException;
import java.time.YearMonth;
import java.util.List;

/**
 * One kind of monthly report (Template Method).
 * To add a report: write a subclass and add it to ALL. Saving, the monthly schedule,
 * the protocol and the Administrator screen then work for it without any change.
 */
public abstract class MonthlyReport {

    public static final List<MonthlyReport> ALL =
            List.of(new UtilizationMonthlyReport(), new SlaMonthlyReport());

    private final String name;
    private final String unit;

    protected MonthlyReport(String name, String unit) {
        this.name = name;
        this.unit = unit;
    }

    public final String getName() {
        return name;
    }

    protected abstract List<ReportTable.Row> calculateRows(ReportDao dao, YearMonth month) throws SQLException;

    // The saved report of the month, or null.
    protected List<ReportTable.Row> findSaved(ReportDao dao, YearMonth month) throws SQLException {
        return dao.findRows(name, month);
    }

    // Keeps the first saved report of the month.
    protected void save(ReportDao dao, YearMonth month, List<ReportTable.Row> rows) throws SQLException {
        dao.saveRowsIfAbsent(name, month, rows);
    }

    // For the current month, which is still changing: not saved.
    public final ReportTable preview(ReportDao dao, YearMonth month) throws SQLException {
        return table(month, calculateRows(dao, month));
    }

    // For a completed month: calculated once and then read from the database.
    public final ReportTable generate(ReportDao dao, YearMonth month) throws SQLException {
        List<ReportTable.Row> saved = findSaved(dao, month);
        if (saved == null) {
            save(dao, month, calculateRows(dao, month));
            saved = findSaved(dao, month);
        }
        return table(month, saved);
    }

    private ReportTable table(YearMonth month, List<ReportTable.Row> rows) {
        return new ReportTable(name, month, unit, rows);
    }
}
