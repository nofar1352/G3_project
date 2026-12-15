package server.control;

import server.dao.DatabaseConfig;
import server.dao.ReportDao;

import java.sql.DriverManager;
import java.time.*;
import java.util.concurrent.*;

/** Generates the reports of the previous month. Checks every 30 seconds whether a new month began. */
public class MonthlyReportScheduler implements AutoCloseable {

    private ScheduledExecutorService executor;
    private YearMonth completed;

    public synchronized void start() {
        if (executor != null) {
            return;
        }
        executor = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "monthly-reports");
            t.setDaemon(true);
            return t;
        });
        executor.scheduleWithFixedDelay(this::run, 0, 30, TimeUnit.SECONDS);
    }

    private void run() {
        YearMonth month = YearMonth.now(ZoneId.of("Asia/Jerusalem")).minusMonths(1);
        if (month.equals(completed)) {
            return;
        }
        try (var db = DriverManager.getConnection(
                DatabaseConfig.getUrl(), DatabaseConfig.getUser(), DatabaseConfig.getPassword())) {
            new ReportController(new ReportDao(db)).generateAll(month);
            completed = month;
        } catch (Exception e) {
            System.err.println("Monthly reports: " + e.getMessage());
        }
    }

    public synchronized void close() {
        if (executor != null) {
            executor.shutdownNow();
            executor = null;
        }
    }
}
