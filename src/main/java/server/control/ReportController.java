package server.control;

import common.entity.ReportTable;
import common.entity.UserRole;
import server.dao.ReportDao;

import java.sql.SQLException;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.List;
import java.util.Objects;

/** Monthly management reports. The kinds of reports are listed in MonthlyReport.ALL. */
public class ReportController {

    static final ZoneId ZONE = ZoneId.of("Asia/Jerusalem");

    private final ReportDao dao;
    private final List<MonthlyReport> reports;

    public ReportController(ReportDao dao) {
        this(dao, MonthlyReport.ALL);
    }

    public ReportController(ReportDao dao, List<MonthlyReport> reports) {
        this.dao = Objects.requireNonNull(dao);
        this.reports = List.copyOf(reports);
    }

    public List<String> getReportNames(UserRole role) {
        authorize(role);
        return reports.stream().map(MonthlyReport::getName).toList();
    }

    // A completed month is generated and saved on first use. The current month is only a preview.
    public ReportTable view(UserRole role, String name, YearMonth month) throws SQLException {
        authorize(role);
        MonthlyReport report = reports.stream().filter(r -> r.getName().equals(name)).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Unknown report: " + name));
        YearMonth current = YearMonth.now(ZONE);
        if (month == null || month.isAfter(current)) {
            throw new IllegalArgumentException("Select the current month or a past month");
        }
        return month.equals(current) ? report.preview(dao, month) : report.generate(dao, month);
    }

    // Called by the server at the end of every month.
    public void generateAll(YearMonth month) throws SQLException {
        if (!month.isBefore(YearMonth.now(ZONE))) {
            throw new IllegalArgumentException("Select a completed month");
        }
        for (MonthlyReport report : reports) {
            report.generate(dao, month);
        }
    }

    private static void authorize(UserRole role) {
        if (role != UserRole.Administrator) {
            throw new SecurityException("Administrator required");
        }
    }
}
