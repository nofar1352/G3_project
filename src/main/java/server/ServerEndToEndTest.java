package server;

import client.CrisisClient;
import il.ac.braude.ocsfplus.protocol.ResponseStatus;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;

/**
 * End-to-end test through the real network: CrisisClient -> OCSF -> CrisisServer
 * -> controllers -> MySQL (schema crisissync_test, rebuilt on every run).
 * Covers LOGIN, role checks, completion (AT-03/AT-04), live broadcast,
 * cancellation and the audit log.
 *
 * Run from the project root with MYSQL_PASSWORD set (see DatabaseConfig).
 */
public class ServerEndToEndTest {

    private static final int PORT = 5590;
    private static final String PASSWORD = "test"; // all users in test_data_member2.sql
    private static int passed = 0;

    public static void main(String[] args) throws Exception {
        TaskCompletionTest.resetTestDatabase();
        // Point the server at the test schema, never at the real CrisisSync.
        System.setProperty("MYSQL_URL", TaskCompletionTest.urlFor(TaskCompletionTest.TEST_DB));

        CrisisServer server = new CrisisServer(PORT);
        server.listen();

        CrisisClient commanderA = connect();
        CrisisClient commanderB = connect();
        CrisisClient dispatcher = connect();
        CrisisClient admin = connect();
        try {
            // ---------- LOGIN ----------
            check(rejectedWith(commanderA.login("commanderA", "wrong"), ResponseStatus.BAD_REQUEST),
                    "LOGIN with a wrong password is rejected");
            check(get(commanderA.login("commanderA", PASSWORD))
                    .userId() == 101, "commanderA logs in as user 101");

            check(get(commanderB.login("commanderB", PASSWORD))
                    .userId() == 102, "commanderB logs in as user 102");

            check(get(dispatcher.login("dispatcher", PASSWORD))
                    .userId() == 2, "dispatcher logs in as user 2");

            check(get(admin.login("admin", PASSWORD))
                    .userId() == 1, "admin logs in as user 1");

            // The dispatcher's screen listens for live updates (Observer).
            CountDownLatch pushed = new CountDownLatch(1);
            dispatcher.onTasksUpdated(pushed::countDown);

            // ---------- AT-04 over the network ----------
            check(rejectedWith(commanderB.completeTask(10), ResponseStatus.BAD_REQUEST),
                    "AT-04 commanderB cannot complete task 10");
            check(rejectedWith(commanderA.cancelTask(20), ResponseStatus.BAD_REQUEST),
                    "A Field Commander cannot cancel tasks (role check)");

            // ---------- AT-03 over the network + broadcast ----------
            get(commanderA.completeTask(10));
            check(true, "AT-03 commanderA completes task 10");
            check(pushed.await(5, TimeUnit.SECONDS),
                    "Broadcast: the dispatcher's client got TASKS_UPDATED");
            check(rejectedWith(commanderA.completeTask(10), ResponseStatus.CONFLICT),
                    "Completing task 10 again -> CONFLICT (not Active)");

            // ---------- Cancellation ----------
            check(get(dispatcher.countCancellation(20)) == 3, "Dispatcher: cancelling task 20 affects 3 tasks");
            check(get(dispatcher.cancelTask(20)) == 3, "Dispatcher cancels 3 tasks");

            // ---------- Reservation wiring (no package defined for task 15 -> conflict, not error) ----------
            check(!get(dispatcher.reservePackage(15, List.of(101, 301))),
                    "RESERVE without a matching package returns false (conflict)");

            // ---------- Audit log ----------
            check(rejectedWith(dispatcher.getAuditLog(100), ResponseStatus.BAD_REQUEST),
                    "Dispatcher may not read the audit log");
            check(get(admin.getAuditLog(100)).size() == 6,
                    "Administrator reads 6 audit entries (1 complete, 2 promotions, 3 cancels)");
        } finally {
            for (CrisisClient c : List.of(commanderA, commanderB, dispatcher, admin)) {
                c.disconnect();
            }
            server.close();
        }

        System.out.println();
        System.out.println("ALL " + passed + " END-TO-END CHECKS PASSED");
    }

    private static CrisisClient connect() throws Exception {
        CrisisClient client = new CrisisClient("127.0.0.1", PORT);
        client.connect();
        return client;
    }

    private static <T> T get(CompletableFuture<T> future) throws Exception {
        return future.get(10, TimeUnit.SECONDS);
    }

    // True if the server answered with the expected non-OK status.
    private static boolean rejectedWith(CompletableFuture<?> future, ResponseStatus expected) throws Exception {
        try {
            get(future);
            return false;
        } catch (ExecutionException e) {
            return e.getCause() instanceof CrisisClient.ServerRejectedException rejected
                    && rejected.getStatus() == expected;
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
