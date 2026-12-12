package server.control;
import common.entity.*;
import server.dao.ReportDao;
import java.sql.SQLException;
import java.time.*;
public class ReportController {
    private final ReportDao dao;
    public ReportController(ReportDao dao) { this.dao = dao; }
    private void authorize(UserRole role) { if (role != UserRole.Administrator) throw new SecurityException("Administrator required"); }
    public UtilizationReport viewUtilization(UserRole role) throws SQLException { authorize(role); return dao.calculateUtilization(); }
    public MonthlySlaReport viewReport(UserRole role, YearMonth month) throws SQLException { authorize(role); return dao.findByMonth(month); }
    public MonthlySlaReport generateHistoricalReport(UserRole role, YearMonth month) throws SQLException { authorize(role); return generateMonthlyReport(month); }
    public MonthlySlaReport generateMonthlyReport(YearMonth month) throws SQLException {
        if (!month.isBefore(YearMonth.now(ZoneId.of("Asia/Jerusalem")))) throw new IllegalArgumentException("Select a completed month");
        var existing = dao.findByMonth(month);
        return existing != null ? existing : dao.saveIfAbsent(dao.calculate(month));
    }
}
