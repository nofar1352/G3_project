package server;

import client.CrisisClient;
import common.entity.*;
import common.protocol.Messages.*;
import server.control.MonthlyReport;
import server.control.ReportController;
import server.control.SettlementAdapter;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

/**
 * End-to-end test of the full-system features, through the real network and MySQL
 * (schema crisissync_test, rebuilt on every run): task tree planning, automatic
 * allocation, equipment failure and replacement, event life-cycle with settlement,
 * accounts, initial data, reports, history and audit.
 *
 * Run from the project root with MYSQL_PASSWORD set (see DatabaseConfig).
 */
public class FullSystemTest {

    private static final int PORT = 5591;
    private static int passed = 0;

    public static void main(String[] args) throws Exception {
        TaskCompletionTest.resetTestDatabase("demo_data.sql");
        System.setProperty("MYSQL_URL", TaskCompletionTest.urlFor(TaskCompletionTest.TEST_DB));

        CrisisServer server = new CrisisServer(PORT);
        server.listen();
        try (Session admin = new Session("admin"); Session dispatcher = new Session("dispatcher");
             Session dispatcher2 = new Session("dispatcher2"); Session logistics = new Session("logistics");
             Session commander = new Session("commanderD"); Session crew = new Session("crew")) {
            planning(dispatcher.client, commander.client);
            allocation(dispatcher.client, dispatcher2.client);
            failureAndSettlement(dispatcher.client, admin.client);
            resources(logistics.client, crew.client, admin.client);
            administration(admin.client, dispatcher.client);
        } finally {
            server.close();
        }
        System.out.println("\nALL " + passed + " FULL SYSTEM CHECKS PASSED");
    }

    private static void planning(CrisisClient dispatcher, CrisisClient commander) throws Exception {
        List<String> needs = List.of("FieldCommander", "Ambulance");
        int first = get(dispatcher.createTask(101, "First", 30, needs, List.of()));
        int second = get(dispatcher.createTask(101, "Second", 30, needs, List.of(first)));
        int third = get(dispatcher.createTask(101, "Third", 30, needs, List.of(second)));
        String status = get(dispatcher.getEventStatus(101));
        check(status.contains("Task " + first + ": First\nStatus: Ready"), "A task without predecessors is created Ready");
        check(status.contains("Task " + second + ": Second\nStatus: Blocked"), "A task with an open predecessor is created Blocked");
        check(status.contains("Requires: FieldCommander, Ambulance"), "Event status shows the required package");
        check(status.contains("Building collapse") && status.contains("Location: Haifa"), "Event status shows the event details");

        check(rejected(dispatcher.createTask(101, "Bad", 30, List.of("Ambulance"), List.of()), "FieldCommander"),
                "A package without a Field Commander is rejected");
        check(rejected(dispatcher.createTask(101, "Bad", 30, needs, List.of(103)), "not a task of this event"),
                "A predecessor from another event is rejected");
        check(rejected(dispatcher.createTask(103, "Bad", 30, needs, List.of()), "not open"),
                "A task cannot be added to a closed event");
        check(rejected(commander.createTask(101, "Bad", 30, needs, List.of()), "Dispatcher"),
                "Only a Dispatcher creates tasks");

        check(rejected(dispatcher.changeDependencies(second, List.of(third)), "cycle"), "A direct cycle is rejected");
        check(rejected(dispatcher.changeDependencies(second, List.of(first, second)), "cycle"), "A self dependency is rejected");
        int fourth = get(dispatcher.createTask(101, "Fourth", 30, needs, List.of(third)));
        check(rejected(dispatcher.changeDependencies(second, List.of(fourth)), "cycle"), "An indirect cycle is rejected");
        check(get(dispatcher.getEventStatus(101)).contains("Task " + first + " -> Task " + second),
                "A rejected change keeps the old dependencies");
        check(rejected(dispatcher.changeDependencies(first, List.of(101)), "Blocked"),
                "Dependencies of a Ready task are locked");
        check(get(dispatcher.changeDependencies(third, List.of(second, 101))).equals("Blocked"),
                "Dependencies of a Blocked task are changed");
        check(get(dispatcher.changeDependencies(third, List.of())).equals("Ready"),
                "A task with no open predecessor left becomes Ready");
        for (int task : List.of(first, third)) {
            get(dispatcher.cancelTask(task));
        }
    }

    // Both events are closest to bulldozer 401 and commander 501.
    private static void allocation(CrisisClient one, CrisisClient two) throws Exception {
        check(rejected(one.allocatePackage(102, "closest"), "failed"), "A Blocked task cannot be allocated");
        CompletableFuture<Boolean> a = one.allocatePackage(101, "closest");
        CompletableFuture<Boolean> b = two.allocatePackage(103, "closest");
        check(get(a) && get(b), "Two simultaneous allocations for the same resources both succeed");
        String both = get(one.getEventStatus(101)) + get(one.getEventStatus(102));
        check(both.contains("401 - Bulldozer") && both.contains("402 - Bulldozer"),
                "One of them got the next closest bulldozer");
    }

    private static void failureAndSettlement(CrisisClient dispatcher, CrisisClient admin) throws Exception {
        // Which commander got task 101 depends on who won the race.
        boolean byD = get(dispatcher.getEventStatus(101)).contains("501 -");
        try (Session assigned = new Session(byD ? "commanderD" : "commanderE");
             Session other = new Session(byD ? "commanderE" : "commanderD")) {
            CrisisClient commander = assigned.client;
            int failed = get(dispatcher.getEventStatus(101)).contains("401 -") ? 401 : 402;
            check(get(commander.getMyEvents()).contains(101), "The commander sees the assigned event");

            check(get(commander.getEventStatus(101)).contains("Elapsed: 0 min"), "The commander views the status of the assigned event");
            check(rejected(other.client.getEventStatus(101), "not assigned"), "Another commander cannot view the event");
            check(!get(admin.getEventStatus(101)).isBlank(), "The Administrator views every event");
            try (Session logistics = new Session("logistics")) {
                check(rejected(logistics.client.getEventStatus(101), "not assigned"), "The Logistics Officer cannot view event status");
            }

            CountDownLatch alerted = new CountDownLatch(1);
            AtomicReference<EquipmentFailureNotification> alert = new AtomicReference<>();
            dispatcher.onEquipmentFailure(n -> {
                alert.set(n);
                alerted.countDown();
            });
            check(rejected(other.client.reportFailure(failed), "not assigned"), "Another commander cannot report the failure");
            get(commander.reportFailure(failed));
            check(alerted.await(5, TimeUnit.SECONDS) && alert.get().taskId() == 101 && alert.get().equipmentId() == failed,
                    "The dispatcher is alerted about the failure");
            check(get(dispatcher.getEventStatus(101)).contains("Replacement needed: equipment " + failed),
                    "Event status shows the needed replacement");
            check(rejected(dispatcher.replaceResource(101, failed, 403), "same type"),
                    "A replacement of another type is rejected");

            // Both bulldozers are taken, so the other task is cancelled to free one.
            get(dispatcher.cancelTask(103));
            get(dispatcher.replaceResource(101, failed, failed == 401 ? 402 : 401));
            check(!get(dispatcher.getEventStatus(101)).contains("Replacement needed"), "The equipment is replaced");

            check(rejected(commander.completeTask(101), "usage"), "Completion needs usage data");
            for (String record : get(commander.getUsageByTask(101))) {
                get(commander.updateUsage(101, Integer.parseInt(record.split(" ")[0]),
                        new BigDecimal("2"), new BigDecimal("10")));
            }
            get(commander.completeTask(101));
            check(get(dispatcher.getEventStatus(101)).contains("Task 102: Treat the injured\nStatus: Ready"),
                    "Completion promotes the next task");
        }
        check(!get(dispatcher.closeEvent(101)), "An event with open tasks is not closed");
        get(dispatcher.cancelTask(102));
        SettlementAdapter.setRejectionSimulated(true);
        check(rejected(dispatcher.closeEvent(101), "rejected"), "The dispatcher is told that the settlement was rejected");
        check(get(dispatcher.getEventStatus(101)).contains("Event status: Open"), "A rejected settlement leaves the event open");
        SettlementAdapter.setRejectionSimulated(false);
        check(get(dispatcher.closeEvent(101)), "The event is settled and closed");

        EventHistory history = get(admin.getEventHistory(101));
        check(history.settlement() != null && history.event().status() == EventStatus.Closed, "History shows the settlement");
        String timeline = String.join("\n", history.timeline());
        for (String action : List.of("CREATE", "CHANGE_DEPENDENCIES", "RESERVE", "REPLACE_RESOURCE", "UPDATE_USAGE",
                "COMPLETE", "PROMOTE_READY", "CANCEL", "SETTLE", "CLOSE")) {
            check(timeline.contains("| " + action + " |"), "Timeline contains " + action);
        }
        check(history.tasks().stream().anyMatch(t -> t.contains("Clear rubble") && t.contains("Bulldozer")),
                "History shows the resources of each task");

        int opened = get(dispatcher.openEvent("Test fire", EventType.Fire, "Haifa", 32.8, 35.0));
        get(dispatcher.cancelEvent(opened));
        timeline = String.join("\n", get(admin.getEventHistory(opened)).timeline());
        check(timeline.contains("| OPEN |") && timeline.contains("| CANCEL |"), "Opening and cancelling an event are audited");

        // Every task was cancelled before any resource was reserved.
        int unused = get(dispatcher.openEvent("False alarm", EventType.Fire, "Haifa", null, null));
        int task = get(dispatcher.createTask(unused, "Check", 30, List.of("FieldCommander"), List.of()));
        check(!get(dispatcher.closeEvent(unused)), "An event with a Ready task is not closed");
        get(dispatcher.cancelTask(task));
        check(get(dispatcher.closeEvent(unused)), "An event that used no resources can be closed");
        check(get(admin.getEventHistory(unused)).settlement() != null, "Its settlement is saved with no cost");
        check(rejected(dispatcher.openEvent("Bad", EventType.Fire, "Haifa", 95.0, 35.0), "latitude"),
                "Invalid coordinates are rejected");
    }

    private static void resources(CrisisClient logistics, CrisisClient crew, CrisisClient admin) throws Exception {
        get(logistics.updateStatus(405, ResourceStatus.OutOfService));
        get(logistics.moveEquipment(405, 2));
        Equipment truck = get(logistics.getAllEquipment()).stream().filter(e -> e.getId() == 405).findFirst().orElseThrow();
        get(logistics.updateEquipment(405, ResourceStatus.Available, 1, truck.getVersion()));
        get(crew.startShift(504, false));
        get(crew.startShift(504, true));
        int before = get(admin.getAuditLog(500)).size();
        check(fails(logistics.updateEquipment(405, ResourceStatus.Available, 1, truck.getVersion())),
                "An outdated equipment update is rejected");
        check(get(admin.getAuditLog(500)).size() == before, "A rejected update is not audited");
        List<String> actions = get(admin.getAuditLog(500)).stream().map(AuditLogEntry::getAction).toList();
        check(actions.containsAll(List.of("UPDATE_STATUS", "MOVE_EQUIPMENT", "UPDATE_EQUIPMENT", "UPDATE_SHIFT", "REPORT_FAILURE")),
                "Equipment and shift changes are audited");
        // ---------- vacation or illness, set by the Logistics Officer ----------
        get(logistics.updateCrewAvailability(506, false));
        check(get(logistics.getAllCrew()).stream().anyMatch(c -> c.getId() == 506 && !c.isAvailable()),
                "The Logistics Officer marks a crew member as unavailable");
        check(!get(logistics.getAvailableResources()).contains(506), "An unavailable crew member is not offered for tasks");
        get(logistics.updateCrewAvailability(506, true));
        check(get(logistics.getAvailableResources()).contains(506), "The crew member is available again");
        check(get(admin.getAuditLog(500)).stream().filter(a -> a.getAction().equals("UPDATE_AVAILABILITY")).count() == 2,
                "Crew availability changes are audited");
        check(fails(logistics.updateCrewAvailability(401, false)), "Equipment is not a crew member");
        check(fails(crew.updateCrewAvailability(506, false)), "Only the Logistics Officer updates other crew members");
        check(fails(crew.startShift(503, false)), "A crew member cannot change someone else's shift");
    }

    private static void administration(CrisisClient admin, CrisisClient dispatcher) throws Exception {
        // ---------- accounts ----------
        int id = get(admin.saveAccount(new AccountRequest(null, "newuser", "first", UserRole.Dispatcher, null)));
        new Session("newuser", "first").close();
        get(admin.saveAccount(new AccountRequest(id, "renamed", "", UserRole.LogisticsOfficer, null)));
        try (Session renamed = new Session("renamed", "first")) {
            check(!get(renamed.client.getAllEquipment()).isEmpty(), "Account updated: new name and role, same password");
        }
        check(rejected(admin.saveAccount(new AccountRequest(null, "admin", "x", UserRole.Dispatcher, null)), "taken"),
                "A duplicate username is rejected");
        check(rejected(admin.saveAccount(new AccountRequest(null, "y", "x", UserRole.FieldCommander, null)), "crew member"),
                "A Field Commander must be linked to a crew member");
        check(rejected(admin.saveAccount(new AccountRequest(null, "y", "x", UserRole.FieldCommander, 501)), "already"),
                "A crew member has only one account");
        check(rejected(admin.saveAccount(new AccountRequest(1, "admin", "", UserRole.Dispatcher, null)), "own"),
                "The administrator cannot remove their own role");
        check(fails(dispatcher.saveAccount(new AccountRequest(null, "y", "x", UserRole.Administrator, null))),
                "Only the Administrator manages accounts");

        // ---------- initial data ----------
        String json = Files.readString(Path.of("database", "initial_data.json"));
        get(admin.loadInitialData(json));
        try (Session loaded = new Session("commanderJ")) {
            check(get(loaded.client.getMyEvents()).isEmpty(), "Initial data loaded: the new commander logs in");
        }
        int accounts = get(admin.listAccounts()).size();
        check(rejected(admin.loadInitialData(json.replace("901", "990").replace("dispatcher3", "other")), "nothing was saved"),
                "Loading existing data again is rejected");
        check(get(admin.listAccounts()).size() == accounts, "A failed load saves nothing");
        check(rejected(admin.loadInitialData("not json"), "not a valid"), "An invalid file is rejected");

        // ---------- reports: 12 of 720 hours in November ----------
        YearMonth november = YearMonth.of(2026, 11);
        check(get(admin.getReportNames()).equals(List.of("Resource Utilization", "SLA")), "The server lists its reports");
        ReportTable report = get(admin.getReport("Resource Utilization", november));
        check(Math.abs(value(report, "Generator") - 100.0 * 12 / 720) < 0.001, "Utilization is computed from the usage of the month");
        check(value(report, "Bulldozer") == 0, "Usage outside the month is not counted");
        check(Math.abs(value(get(admin.getReport("SLA", november)), "HazmatLeak") - 12.5) < 0.001, "SLA report: 12.5 hours");
        try (var db = java.sql.DriverManager.getConnection(server.dao.DatabaseConfig.getUrl(),
                server.dao.DatabaseConfig.getUser(), server.dao.DatabaseConfig.getPassword());
             var s = db.createStatement()) {
            for (String table : List.of("monthly_reports", "monthly_sla_reports")) {
                try (var r = s.executeQuery("SELECT COUNT(*) FROM " + table + " WHERE month='"
                        + YearMonth.now().minusMonths(1) + "'")) {
                    r.next();
                    check(r.getInt(1) == 1, "The server saved last month's report by itself: " + table);
                }
            }
            s.executeUpdate("UPDATE resource_usage SET endedAt = startedAt WHERE taskId = 104");
            check(get(admin.getReport("Resource Utilization", november)).equals(report), "A saved report does not change later");

            // A new report needs only this class.
            MonthlyReport added = new MonthlyReport("Example", "events") {
                @Override
                protected List<ReportTable.Row> calculateRows(server.dao.ReportDao dao, YearMonth month) {
                    return List.of(new ReportTable.Row("Events", "Fire", 3));
                }
            };
            ReportController reports = new ReportController(new server.dao.ReportDao(db), List.of(added));
            reports.generateAll(november);
            check(value(reports.view(UserRole.Administrator, "Example", november), "Fire") == 3,
                    "A new kind of report is generated, saved and viewed with one class");
        }
        check(get(admin.getReport("SLA", YearMonth.now())).month().equals(YearMonth.now()), "The current month can be previewed");
        check(rejected(admin.getReport("SLA", YearMonth.now().plusMonths(1)), "month"), "A future month is rejected");
        check(rejected(admin.getReport("Nothing", november), "Unknown"), "An unknown report is rejected");
        check(fails(dispatcher.getReport("SLA", november)), "Only the Administrator views reports");

        // ---------- event filters ----------
        List<EventSummary> found = get(admin.listEvents(new EventFilter(
                LocalDate.of(2026, 11, 10), LocalDate.of(2026, 11, 10), EventType.HazmatLeak, EventStatus.Closed)));
        check(found.size() == 1 && found.getFirst().id() == 103, "Events are filtered by date, type and status");
        check(get(admin.listEvents(new EventFilter(null, null, null, EventStatus.Cancelled))).size() == 1,
                "Events are filtered by status only");
        check(fails(dispatcher.getEventHistory(101)), "Only the Administrator views event history");
    }

    private static double value(ReportTable report, String label) {
        return report.rows().stream().filter(row -> row.label().equals(label)).findFirst().orElseThrow().value();
    }

    // ------------------------------------------------------------------
    // Helpers
    // ------------------------------------------------------------------

    private static final class Session implements AutoCloseable {
        final CrisisClient client = new CrisisClient("127.0.0.1", PORT);

        Session(String username) throws Exception {
            this(username, "test");
        }

        Session(String username, String password) throws Exception {
            client.connect();
            get(client.login(username, password));
        }

        @Override
        public void close() {
            client.disconnect();
        }
    }

    private static <T> T get(CompletableFuture<T> future) throws Exception {
        return future.get(15, TimeUnit.SECONDS);
    }

    private static boolean fails(CompletableFuture<?> future) throws Exception {
        return rejected(future, "");
    }

    // True if the server refused the request with a message that contains the text.
    private static boolean rejected(CompletableFuture<?> future, String text) throws Exception {
        try {
            get(future);
            return false;
        } catch (ExecutionException e) {
            if (e.getCause() instanceof CrisisClient.ServerRejectedException r
                    && String.valueOf(r.getMessage()).contains(text)) {
                return true;
            }
            System.out.println("Unexpected answer: " + e.getCause());
            return false;
        }
    }

    private static void check(boolean ok, String description) {
        if (!ok) {
            throw new IllegalStateException("FAIL: " + description);
        }
        passed++;
        System.out.println("PASS: " + description);
    }
}
