package server.dao;

import com.google.gson.Gson;
import common.entity.*;

import java.sql.*;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

public class ReportDao {

    private final Connection db;

    public ReportDao(Connection db) {
        this.db = db;
    }

    // Reserved time inside the month / length of the month (for the current month: the time so far).
    public UtilizationReport calculateUtilization(YearMonth month) throws SQLException {
        LocalDateTime start = month.atDay(1).atStartOfDay();
        LocalDateTime end = month.plusMonths(1).atDay(1).atStartOfDay();
        if (end.isAfter(LocalDateTime.now())) {
            end = LocalDateTime.now();
        }
        double monthMicros = Duration.between(start, end).toNanos() / 1000.0;
        String sql = """
            SELECT r.id, e.equipmentType, c.crewRole,
                   COALESCE(SUM(GREATEST(0, TIMESTAMPDIFF(MICROSECOND,
                       GREATEST(ru.startedAt, p.monthStart),
                       LEAST(COALESCE(ru.endedAt, p.monthEnd), p.monthEnd)))), 0) AS reservedMicros
            FROM resources r
            CROSS JOIN (SELECT CAST(? AS DATETIME(6)) AS monthStart, CAST(? AS DATETIME(6)) AS monthEnd) p
            LEFT JOIN equipment e ON e.id = r.id
            LEFT JOIN crew_members c ON c.id = r.id
            LEFT JOIN resource_usage ru ON ru.resourceId = r.id
            WHERE e.id IS NOT NULL OR c.id IS NOT NULL
            GROUP BY r.id, e.equipmentType, c.crewRole
            ORDER BY r.id
            """;
        List<UtilizationReport.Line> lines = new ArrayList<>();
        try (var p = db.prepareStatement(sql)) {
            p.setObject(1, start);
            p.setObject(2, end);
            try (var r = p.executeQuery()) {
                while (r.next()) {
                    boolean equipment = r.getString("equipmentType") != null;
                    lines.add(new UtilizationReport.Line(r.getInt("id"), equipment,
                            r.getString(equipment ? "equipmentType" : "crewRole"),
                            100.0 * r.getDouble("reservedMicros") / monthMicros));
                }
            }
        }
        return new UtilizationReport(month, lines);
    }

    // The saved SLA report of a month, or null.
    public MonthlySlaReport findByMonth(YearMonth month) throws SQLException {
        try (var p = db.prepareStatement("SELECT averageDurations FROM monthly_sla_reports WHERE month=?")) {
            p.setString(1, month.toString());
            try (var rs = p.executeQuery()) {
                if (!rs.next()) {
                    return null;
                }
                Map<EventType, Double> values = new EnumMap<>(EventType.class);
                String json = rs.getString(1).trim();
                String body = json.substring(1, json.length() - 1).trim();
                if (!body.isEmpty()) {
                    for (String entry : body.split(",")) {
                        String[] pair = entry.split(":", 2);
                        values.put(EventType.valueOf(pair[0].trim().replace("\"", "")),
                                Double.parseDouble(pair[1].trim()));
                    }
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
            try (var rs = p.executeQuery()) {
                while (rs.next()) {
                    values.put(EventType.valueOf(rs.getString(1)), rs.getDouble(2));
                }
            }
        }
        return new MonthlySlaReport(month, values);
    }

    // The first saved report of a month is kept.
    public MonthlySlaReport saveIfAbsent(MonthlySlaReport report) throws SQLException {
        var json = new java.util.StringJoiner(",", "{", "}");
        report.averageDurations().forEach((type, hours) ->
                json.add("\"" + type.name() + "\":" + hours));
        try (var p = db.prepareStatement("INSERT INTO monthly_sla_reports(month,averageDurations,savedAt) "
                + "VALUES (?,?,CURRENT_TIMESTAMP(6)) ON DUPLICATE KEY UPDATE month=monthly_sla_reports.month")) {
            p.setString(1, report.month().toString());
            p.setString(2, json.toString());
            p.executeUpdate();
        }
        return findByMonth(report.month());
    }

    // Rows of a saved report, or null if this month was not saved.
    public List<ReportTable.Row> findRows(String name, YearMonth month) throws SQLException {
        try (var p = db.prepareStatement("SELECT content FROM monthly_reports WHERE name=? AND month=?")) {
            p.setString(1, name);
            p.setString(2, month.toString());
            try (var r = p.executeQuery()) {
                return r.next() ? List.of(new Gson().fromJson(r.getString(1), ReportTable.Row[].class)) : null;
            }
        }
    }

    // The first saved report of a month is kept.
    public void saveRowsIfAbsent(String name, YearMonth month, List<ReportTable.Row> rows) throws SQLException {
        try (var p = db.prepareStatement("INSERT INTO monthly_reports(name,month,content,savedAt) "
                + "VALUES (?,?,?,CURRENT_TIMESTAMP(6)) ON DUPLICATE KEY UPDATE month=monthly_reports.month")) {
            p.setString(1, name);
            p.setString(2, month.toString());
            p.setString(3, new Gson().toJson(rows));
            p.executeUpdate();
        }
    }
}
