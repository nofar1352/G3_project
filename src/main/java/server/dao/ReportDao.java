package server.dao;
import common.entity.*;
import java.sql.*;
import java.time.YearMonth;
import java.util.EnumMap;
import java.util.Map;
public class ReportDao {
    private final Connection db;
    public ReportDao(Connection db) { this.db = db; }
    public UtilizationReport calculateUtilization() throws SQLException {
        try (var p = db.prepareStatement("SELECT COUNT(*), COUNT(CASE WHEN status='Reserved' THEN 1 END) FROM resources"); var r = p.executeQuery()) {
            r.next(); return new UtilizationReport(r.getLong(1),r.getLong(2));
        }
    }
    public MonthlySlaReport findByMonth(YearMonth month) throws SQLException {
        try (var p = db.prepareStatement("SELECT averageDurations FROM monthly_sla_reports WHERE month=?")) {
            p.setString(1, month.toString());
            try (var rs = p.executeQuery()) {
                if (!rs.next()) return null;
                Map<EventType, Double> values = new EnumMap<>(EventType.class);
                String json = rs.getString(1).trim();
                String body = json.substring(1, json.length()-1).trim();
                if (!body.isEmpty()) for (String entry : body.split(",")) {
                    String[] pair = entry.split(":", 2);
                    values.put(EventType.valueOf(pair[0].trim().replace("\"", "")), Double.parseDouble(pair[1].trim()));
                }
                return new MonthlySlaReport(month, values);
            }
        }
    }
    public MonthlySlaReport calculate(YearMonth month) throws SQLException {
        String sql = """
            SELECT e.type, AVG(TIMESTAMPDIFF(MICROSECOND,e.openedAt,t.lastCompleted)/3600000000.0) AS hours
            FROM events e JOIN (SELECT eventId, MAX(completedAt) AS lastCompleted FROM tasks
                GROUP BY eventId HAVING SUM(CASE WHEN status <> 'Completed' OR completedAt IS NULL THEN 1 ELSE 0 END)=0) t
            ON e.id=t.eventId WHERE e.status <> 'Cancelled' AND t.lastCompleted >= ? AND t.lastCompleted < ?
            GROUP BY e.type
            """;
        Map<EventType, Double> values = new EnumMap<>(EventType.class);
        try (var p = db.prepareStatement(sql)) {
            p.setTimestamp(1, Timestamp.valueOf(month.atDay(1).atStartOfDay()));
            p.setTimestamp(2, Timestamp.valueOf(month.plusMonths(1).atDay(1).atStartOfDay()));
            try (var rs = p.executeQuery()) { while (rs.next()) values.put(EventType.valueOf(rs.getString(1)), rs.getDouble(2)); }
        }
        return new MonthlySlaReport(month, values);
    }
    public MonthlySlaReport saveIfAbsent(MonthlySlaReport report) throws SQLException {
        var json = new java.util.StringJoiner(",", "{", "}");
        report.averageDurations().forEach((type,hours) -> json.add("\""+type.name()+"\":"+hours));
        try (var p = db.prepareStatement("INSERT INTO monthly_sla_reports(month,averageDurations,savedAt) VALUES (?,?,CURRENT_TIMESTAMP(6)) ON DUPLICATE KEY UPDATE month=monthly_sla_reports.month")) {
            p.setString(1, report.month().toString()); p.setString(2,json.toString()); p.executeUpdate();
        }
        return findByMonth(report.month());
    }
}
