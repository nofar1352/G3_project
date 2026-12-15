package server;

import server.dao.DatabaseConfig;
import common.entity.AuditLogEntry;
import server.control.AuditController;
import server.control.TaskController;
import server.control.TaskController.CompletionResult;
import server.dao.AuditLogDao;
import server.dao.ResourceDao;
import server.dao.TaskDao;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Tests task completion (AT-03, AT-04), cancellation and the audit log
 * against a real MySQL, in a SEPARATE schema: crisissync_test.
 * The real CrisisSync schema is never touched.
 *
 * Run from the project root (it reads database/schema.sql and
 * database/test_data_member2.sql). The MySQL password comes from DatabaseConfig,
 * which reads the MYSQL_PASSWORD environment variable when it is set.
 */
public class TaskCompletionTest {

    static final String TEST_DB = "crisissync_test";

    private static final int ADMIN = 1, DISPATCHER = 2;
    private static final int COMMANDER_A = 101, COMMANDER_B = 102, COMMANDER_C = 103;

    private static final AtomicInteger broadcasts = new AtomicInteger();
    private static int passed = 0;

    public static void main(String[] args) throws Exception {
        resetTestDatabase();

        try (Connection db = connect(TEST_DB)) {
            TaskController tasks = taskController(db);
            AuditController audit = auditController(db);

            // ---------- AT-04: another commander cannot complete ----------
            check(tasks.completeTask(COMMANDER_B, 10) == CompletionResult.NOT_AUTHORIZED,
                    "AT-04 Commander B is rejected for task 10");
            check(status(db, 10).equals("Active"), "AT-04 task 10 still Active");
            check(count(db, "SELECT COUNT(*) FROM resources WHERE id IN (101,301) AND status='Reserved'") == 2,
                    "AT-04 resources of task 10 still Reserved");
            check(count(db, "SELECT COUNT(*) FROM task_resources WHERE taskId=10") == 2,
                    "AT-04 reservation rows of task 10 kept");
            check(count(db, "SELECT COUNT(*) FROM audit_logs") == 0, "AT-04 nothing written to the audit log");
            check(broadcasts.get() == 0, "AT-04 no broadcast");

            // ---------- AT-03: assigned commander completes ----------
            check(tasks.completeTask(COMMANDER_A, 10) == CompletionResult.COMPLETED,
                    "AT-03 Commander A completes task 10");
            check(status(db, 10).equals("Completed"), "AT-03 task 10 Completed");
            check(count(db, "SELECT COUNT(*) FROM tasks WHERE id=10 AND completedAt IS NOT NULL") == 1,
                    "AT-03 completedAt recorded");
            check(count(db, "SELECT COUNT(*) FROM resources WHERE id IN (101,301) AND status='Available'") == 2,
                    "AT-03 resources released (Available)");
            check(count(db, "SELECT COUNT(*) FROM task_resources WHERE taskId=10") == 0,
                    "AT-03 reservation rows removed");
            check(status(db, 11).equals("Ready"), "AT-03 task 11 Ready (both predecessors Completed)");
            check(status(db, 13).equals("Ready"), "AT-03 task 13 Ready (only predecessor Completed)");
            check(status(db, 14).equals("Blocked"), "AT-03 task 14 stays Blocked (task 15 not Completed)");
            check(count(db, "SELECT COUNT(*) FROM audit_logs WHERE action='COMPLETE' AND entityId=10 AND userId=101") == 1,
                    "AT-03 completion audited");
            check(count(db, "SELECT COUNT(*) FROM audit_logs WHERE action='PROMOTE_READY'") == 2,
                    "AT-03 two promotions audited");
            check(broadcasts.get() == 1, "AT-03 exactly one broadcast");

            // ---------- edge cases ----------
            check(tasks.completeTask(COMMANDER_A, 10) == CompletionResult.NOT_ACTIVE,
                    "Completing task 10 again -> NOT_ACTIVE");
            check(tasks.completeTask(COMMANDER_A, 999) == CompletionResult.NOT_FOUND,
                    "Unknown task 999 -> NOT_FOUND");

            // ---------- cancellation ----------
            check(throwsSecurity(() -> tasks.cancelTask(COMMANDER_B, 20)),
                    "Cancel by a non-Dispatcher is rejected");
            check(tasks.countCancellation(DISPATCHER, 20) == 3, "Cancelling task 20 affects 3 tasks");
            check(tasks.cancelTask(DISPATCHER, 20) == 3, "Dispatcher cancels 3 tasks");
            check(count(db, "SELECT COUNT(*) FROM tasks WHERE id IN (20,21,22) AND status='Cancelled'") == 3,
                    "Tasks 20, 21, 22 Cancelled");
            check(count(db, "SELECT COUNT(*) FROM resources WHERE id IN (102,201) AND status='Available'") == 2,
                    "Resources of task 20 released");
            check(count(db, "SELECT COUNT(*) FROM audit_logs WHERE action='CANCEL'") == 3, "3 cancellations audited");
            check(tasks.cancelTask(DISPATCHER, 20) == 0, "Cancelling an already cancelled task does nothing");

            // ---------- audit log read ----------
            List<AuditLogEntry> entries = audit.getRecentEntries(ADMIN, 100);
            check(entries.size() == 6, "Administrator reads all 6 audit entries");
            check(throwsSecurity(() -> audit.getRecentEntries(DISPATCHER, 100)),
                    "Dispatcher may not read the audit log");
        }

        // ---------- concurrency: two simultaneous completions of task 30 ----------
        testConcurrentCompletion();

        System.out.println();
        System.out.println("ALL " + passed + " CHECKS PASSED (schema " + TEST_DB + ")");
    }

    // Two threads, two connections, same task at the same moment: exactly one may win.
    private static void testConcurrentCompletion() throws Exception {
        CyclicBarrier start = new CyclicBarrier(2);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            Future<CompletionResult> first = pool.submit(() -> completeConcurrently(start));
            Future<CompletionResult> second = pool.submit(() -> completeConcurrently(start));
            CompletionResult a = first.get(30, TimeUnit.SECONDS);
            CompletionResult b = second.get(30, TimeUnit.SECONDS);
            System.out.println("Concurrent results: " + a + ", " + b);
            check((a == CompletionResult.COMPLETED) != (b == CompletionResult.COMPLETED),
                    "Concurrency: exactly one completion of task 30 succeeds");
        } finally {
            pool.shutdownNow();
        }
        try (Connection db = connect(TEST_DB)) {
            check(count(db, "SELECT COUNT(*) FROM audit_logs WHERE action='COMPLETE' AND entityId=30") == 1,
                    "Concurrency: task 30 completion audited once");
        }
    }

    private static CompletionResult completeConcurrently(CyclicBarrier start) throws Exception {
        try (Connection db = connect(TEST_DB)) {
            TaskController tasks = taskController(db);
            start.await(10, TimeUnit.SECONDS);
            return tasks.completeTask(COMMANDER_C, 30);
        }
    }

    // ------------------------------------------------------------------
    // Setup
    // ------------------------------------------------------------------

    // Also used by ServerEndToEndTest.
    // extraFiles: more data files from the database folder, loaded last.
    static void resetTestDatabase(String... extraFiles) throws Exception {
        String schema = Files.readString(Path.of("database", "schema.sql"), StandardCharsets.UTF_8)
                .replace("CrisisSync", TEST_DB);
        String data = Files.readString(Path.of("database", "test_data_member2.sql"), StandardCharsets.UTF_8);
        String usage = Files.readString(Path.of("database", "test_data_member2_usage.sql"), StandardCharsets.UTF_8);

        try (Connection db = connect(""); Statement s = db.createStatement()) {
            s.execute("DROP DATABASE IF EXISTS " + TEST_DB);
            runScript(s, schema);
            s.execute("USE " + TEST_DB);
            runScript(s, data);
            runScript(s, usage);
            for (String file : extraFiles) {
                runScript(s, Files.readString(Path.of("database", file), StandardCharsets.UTF_8));
            }
        }
        System.out.println("Test schema " + TEST_DB + " created and loaded.");
    }

    private static void runScript(Statement s, String script) throws SQLException {
        StringBuilder sql = new StringBuilder();
        for (String line : script.split("\\R")) {
            if (!line.trim().startsWith("--")) {
                sql.append(line).append('\n');
            }
        }
        for (String statement : sql.toString().split(";")) {
            if (!statement.isBlank()) {
                s.execute(statement);
            }
        }
    }

    private static Connection connect(String database) throws SQLException {
        return DriverManager.getConnection(urlFor(database),
                DatabaseConfig.getUser(), DatabaseConfig.getPassword());
    }

    // The configured URL with its database name replaced, e.g. .../crisissync_test?...
    static String urlFor(String database) {
        return DatabaseConfig.getUrl().replaceFirst("/[^/?]*\\?", "/" + database + "?");
    }

    private static TaskController taskController(Connection db) {
        return new TaskController(new TaskDao(db), new ResourceDao(db), auditController(db),
                id -> id == DISPATCHER, broadcasts::incrementAndGet);
    }

    private static AuditController auditController(Connection db) {
        return new AuditController(new AuditLogDao(db), id -> id == ADMIN);
    }

    // ------------------------------------------------------------------
    // Checks
    // ------------------------------------------------------------------

    private static void check(boolean ok, String description) {
        if (!ok) {
            throw new IllegalStateException("FAIL: " + description);
        }
        passed++;
        System.out.println("PASS: " + description);
    }

    private static boolean throwsSecurity(Runnable action) {
        try {
            action.run();
            return false;
        } catch (SecurityException expected) {
            return true;
        }
    }

    private static String status(Connection db, int taskId) throws SQLException {
        try (Statement s = db.createStatement();
             ResultSet r = s.executeQuery("SELECT status FROM tasks WHERE id=" + taskId)) {
            r.next();
            return r.getString(1);
        }
    }

    private static int count(Connection db, String sql) throws SQLException {
        try (Statement s = db.createStatement(); ResultSet r = s.executeQuery(sql)) {
            r.next();
            return r.getInt(1);
        }
    }
}
