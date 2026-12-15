package server;

import server.dao.*;
import server.control.ReservationController;
import java.sql.*;
import java.util.List;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Tests the prevention of race conditions during concurrent resource reservations.
 *
 * Two threads use separate JDBC connections to reserve resource packages
 * containing the same FieldCommander simultaneously.
 *
 * Verifies that:
 * - Exactly one reservation succeeds.
 * - The successful task becomes Active.
 * - The unsuccessful task remains Ready.
 * - No partial or duplicate resource reservation occurs.
 * - The broadcast callback is invoked exactly once.
 *
 * Authorization, audit and broadcast mechanisms are simulated.
 * Test data is restored after execution.
 *
 * This test demonstrates server-side concurrency control and
 * transaction atomicity in the CrisisSync system.
 */

public class RaceConditionTest {
    private static Connection connect() throws SQLException {
        return DriverManager.getConnection(DatabaseConfig.getUrl(), DatabaseConfig.getUser(), DatabaseConfig.getPassword());
    }
    private static void check(boolean ok, String message) {
        if (!ok) throw new IllegalStateException("FAIL: " + message);
        System.out.println("PASS: " + message);
    }
    private static int count(Connection c, String sql) throws SQLException {
        try (Statement s=c.createStatement(); ResultSet r=s.executeQuery(sql)) { r.next(); return r.getInt(1); }
    }
    private static boolean reserve(int task, List<Integer> ids, CyclicBarrier start, AtomicInteger broadcasts) throws Exception {
        try (Connection c=connect()) {
            try (Statement s=c.createStatement()) { s.execute("SET SESSION innodb_lock_wait_timeout=10"); }
            ReservationController controller=new ReservationController(new TaskDao(c),new ResourceDao(c),id->id==1001,(tx,user,t,rs)->{},broadcasts::incrementAndGet);
            start.await(15,TimeUnit.SECONDS);
            return controller.reserve(1001,task,ids);
        }
    }
    public static void main(String[] args) throws Exception {
        // Separate schema, rebuilt on every run: never touches the real CrisisSync database.
        TaskCompletionTest.resetTestDatabase("test_data_race.sql");
        System.setProperty("MYSQL_URL", TaskCompletionTest.urlFor(TaskCompletionTest.TEST_DB));
        try (Connection c=connect()) {
            check(count(c,"SELECT COUNT(*) FROM tasks WHERE id IN (1001,1003) AND status='Ready' AND version=0 AND startedAt IS NULL")==2,"Initial tasks ready");
            check(count(c,"SELECT COUNT(*) FROM resources WHERE id IN (1001,1003,1004) AND status='Available' AND version=0")==3,"Initial resources available");
            check(count(c,"SELECT COUNT(*) FROM task_resources WHERE taskId IN (1001,1003) OR resourceId IN (1001,1003,1004)")==0,"No existing test reservations");
            ExecutorService pool=Executors.newFixedThreadPool(2);
            CyclicBarrier start=new CyclicBarrier(2);
            AtomicInteger broadcasts=new AtomicInteger();
            try {
                Future<Boolean> a=pool.submit(()->reserve(1001,List.of(1001,1003),start,broadcasts));
                Future<Boolean> b=pool.submit(()->reserve(1003,List.of(1004,1003),start,broadcasts));
                boolean first=a.get(40,TimeUnit.SECONDS), second=b.get(40,TimeUnit.SECONDS);
                System.out.println("Task 1001: "+first+"; Task 1003: "+second);
                check(first!=second,"Exactly one reservation succeeded");
                int winner=first?1001:1003, loser=first?1003:1001;
                int winningResource=first?1001:1004, losingResource=first?1004:1001;
                check(count(c,"SELECT COUNT(*) FROM tasks WHERE id="+winner+" AND status='Active' AND version=1 AND startedAt IS NOT NULL")==1,"Winner active");
                check(count(c,"SELECT COUNT(*) FROM tasks WHERE id="+loser+" AND status='Ready' AND version=0 AND startedAt IS NULL")==1,"Loser remains ready");
                check(count(c,"SELECT COUNT(*) FROM task_resources WHERE taskId="+winner+" AND resourceId IN (1003,"+winningResource+")")==2,"Winner owns both resources");
                check(count(c,"SELECT COUNT(*) FROM resources WHERE id IN (1003,"+winningResource+") AND status='Reserved' AND version=1")==2,"Winning resources reserved");
                check(count(c,"SELECT COUNT(*) FROM task_resources WHERE taskId="+loser)==0 && count(c,"SELECT COUNT(*) FROM resources WHERE id="+losingResource+" AND status='Available' AND version=0")==1,"No partial reservation for loser");
                check(broadcasts.get()==1,"Exactly one broadcast callback");
            } finally {
                pool.shutdownNow();
                if (!pool.awaitTermination(60,TimeUnit.SECONDS)) throw new IllegalStateException("Workers still running; cleanup skipped");
                c.setAutoCommit(false);
                try (Statement s=c.createStatement()) {
                    s.executeUpdate("DELETE FROM task_resources WHERE taskId IN (1001,1003) AND resourceId IN (1001,1003,1004)");
                    s.executeUpdate("UPDATE resources SET status='Available',version=0 WHERE id IN (1001,1003,1004)");
                    s.executeUpdate("UPDATE tasks SET status='Ready',version=0,startedAt=NULL WHERE id IN (1001,1003)");
                    c.commit();
                } catch(SQLException e) { c.rollback(); throw e; }
                finally { c.setAutoCommit(true); }
            }
            System.out.println("All race condition checks passed; test data restored.");
        }
    }
}
