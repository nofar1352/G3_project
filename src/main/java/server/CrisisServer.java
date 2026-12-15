package server;

import common.entity.Equipment;
import server.control.ResourceController;
import common.entity.AuditLogEntry;
import common.entity.Resource;
import common.entity.Event;
import common.entity.UserAccount;
import server.control.AuthenticationController;
import server.control.EventController;
import common.entity.UserRole;
import common.protocol.Messages;
import il.ac.braude.ocsfplus.protocol.MessageEnvelope;
import il.ac.braude.ocsfplus.server.EnhancedServer;
import il.ac.braude.ocsfplus.server.RequestHandler;
import ocsf.server.ConnectionToClient;
import server.control.AuditController;
import server.control.ReservationController;
import server.control.TaskController;
import server.dao.AuditLogDao;
import server.dao.ResourceDao;
import server.dao.TaskDao;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * CrisisSync OCSF server.
 *
 * - One handler per Messages action (Command Dispatcher of EnhancedServer).
 * - After LOGIN the user's id and role are kept on the connection, so a
 *   client can never act as another user (NFR-03).
 * - Every request gets its own JDBC connection, so concurrent clients run
 *   in separate transactions and MySQL row locks decide who wins (NFR-02).
 * - After every committed change, all connected clients get a push (Observer).
 */
public class CrisisServer extends EnhancedServer {

    public static final int DEFAULT_PORT = 5555;

    // Keys for the info saved on each ConnectionToClient.
    private static final String USER_ID = "userId";
    private static final String ROLE = "role";
    private static final String ADDRESS = "address";

    /**
     * Lets a monitor screen (ServerMonitorController) follow what happens.
     * All methods are optional.
     */
    public interface ServerEvents {
        default void clientConnected(String clientId, String ip, String hostName) { }
        default void clientDisconnected(String clientId) { }
        default void log(String line) { }
    }

    private volatile ServerEvents events = new ServerEvents() { };

    public CrisisServer(int port) {
        super(port);
        registerHandlers();
    }

    public void setServerEvents(ServerEvents events)
    {
        this.events = Objects.requireNonNull(events);
    }

    // ------------------------------------------------------------------
    // Handler registration
    // ------------------------------------------------------------------

    private final server.control.MonthlyReportScheduler reportScheduler = new server.control.MonthlyReportScheduler();

    private void registerHandlers() {
        registerHandler(Messages.VIEW_UTILIZATION_REPORT, secured((request, client) -> {
            requireRole(client, UserRole.Administrator);
            try (Connection db = openConnection()) {
                return MessageEnvelope.ok(request, new server.control.ReportController(new server.dao.ReportDao(db)).viewUtilization(UserRole.Administrator));
            }
        }));
        registerHandler(Messages.LIST_ACCOUNTS, secured((request, client) -> {
            requireRole(client, UserRole.Administrator);
            try (Connection db = openConnection()) {
                return MessageEnvelope.ok(request, new server.control.AccountController(new server.dao.UserAccountDao(db)).listAccounts(UserRole.Administrator));
            }
        }));
        registerHandler(Messages.GENERATE_SLA_REPORT, secured((request, client) -> handleReport(request, client, true)));
        registerHandler(Messages.VIEW_SLA_REPORT, secured((request, client) -> handleReport(request, client, false)));
        registerHandler(Messages.LOGIN, this::handleLogin);
        registerHandler(Messages.LOGOUT, this::handleLogout);

        registerHandler(Messages.GET_AVAILABLE_RESOURCES, secured(this::handleGetAvailableResources));
        registerHandler(Messages.RESERVE_PACKAGE, secured(this::handleReservePackage));

        registerHandler(Messages.COMPLETE_TASK, secured(this::handleCompleteTask));
        registerHandler(Messages.COUNT_CANCELLATION, secured(this::handleCountCancellation));
        registerHandler(Messages.CANCEL_TASK, secured(this::handleCancelTask));

        registerHandler(Messages.GET_AUDIT_LOG, secured(this::handleGetAuditLog));

        registerHandler(Messages.UPDATE_RESOURCE_STATUS, secured(this::handleUpdateResourceStatus));
        registerHandler(Messages.MOVE_EQUIPMENT, secured(this::handleMoveEquipment));
        registerHandler(Messages.START_SHIFT, secured(this::handleStartShift));
        registerHandler(Messages.GET_ALL_EQUIPMENT, secured(this::handleGetAllEquipment));
        registerHandler(Messages.REPORT_FAILURE, secured(this::handleReportFailure));
        registerHandler(Messages.OPEN_EVENT, secured(this::handleOpenEvent));
        registerHandler(Messages.CANCEL_EVENT, secured(this::handleCancelEvent));
        registerHandler(Messages.CLOSE_EVENT, secured(this::handleCloseEvent));
        registerHandler(Messages.GET_EVENT_STATUS, secured(this::handleGetEventStatus));
        registerHandler(Messages.UPDATE_EQUIPMENT, secured(this::handleUpdateEquipment));
        registerHandler(Messages.UPDATE_USAGE, secured(this::handleUpdateUsage));
        registerHandler(Messages.GET_EVENTS_BY_COMMANDER, secured(this::handleGetEventsByCommander));
        registerHandler(Messages.GET_USAGE_BY_TASK, secured(this::handleGetUsageByTask));
    }

    // Turns "not logged in" / "wrong role" into a clear BAD_REQUEST answer.
    private RequestHandler secured(RequestHandler handler) {
        return (request, client) -> {
            try {
                return handler.handle(request, client);
            } catch (SecurityException e) {
                log(client, request.getAction() + " DENIED: " + e.getMessage());
                return MessageEnvelope.badRequest(request, e.getMessage());
            }
        };
    }

    // ------------------------------------------------------------------
    // Session
    // ------------------------------------------------------------------

    private MessageEnvelope handleReport(MessageEnvelope request, ConnectionToClient client, boolean generate) throws Exception {
        requireRole(client, UserRole.Administrator);
        var month = request.payloadAs(java.time.YearMonth.class);
        if (month == null || !month.isBefore(java.time.YearMonth.now(java.time.ZoneId.of("Asia/Jerusalem"))))
            return MessageEnvelope.badRequest(request, "Select a completed month");
        try (Connection db = openConnection()) {
            var controller = new server.control.ReportController(new server.dao.ReportDao(db));
            var report = generate ? controller.generateHistoricalReport(UserRole.Administrator, month) : controller.viewReport(UserRole.Administrator, month);
            return report == null ? MessageEnvelope.notFound(request, "Report not found") : MessageEnvelope.ok(request, report);
        }
    }

    private MessageEnvelope handleLogin(
            MessageEnvelope request,
            ConnectionToClient client) throws Exception {

        Messages.LoginRequest login =
                request.payloadAs(Messages.LoginRequest.class);
        getSessionManager().leaveGroup("dispatchers", client);

        client.setInfo(USER_ID, null);
        client.setInfo(ROLE, null);

        try (Connection db = openConnection()) {

            AuthenticationController controller =
                    new AuthenticationController(db);

            UserAccount user = controller.authenticate(
                    login.username(),
                    login.password()
            );

            if (user == null) {

                log(client, "LOGIN failed for " + login.username());

                return MessageEnvelope.badRequest(
                        request, "Wrong username or password");
            }

            client.setInfo(USER_ID, user.getId());
            client.setInfo(ROLE, user.getRole());

            if (user.getRole() == UserRole.Dispatcher) {
                getSessionManager().joinGroup("dispatchers", client);
            }

            log(client, "LOGIN " + user.getUsername()
                    + " as " + user.getRole());
            return MessageEnvelope.ok(
                    request,
                    new Messages.LoginResponse(
                            user.getId(),
                            user.getRole()
                    )
            );
        }

    }

    private MessageEnvelope handleLogout(
            MessageEnvelope request,
            ConnectionToClient client) {

        getSessionManager().leaveGroup("dispatchers", client);

        log(client, "LOGOUT");

        client.setInfo(USER_ID, null);
        client.setInfo(ROLE, null);

        return MessageEnvelope.ok(request, null);
    }

    // ------------------------------------------------------------------
    // Reservation (Nofar's controllers, wired to the protocol)
    // ------------------------------------------------------------------

    private MessageEnvelope handleGetAvailableResources(MessageEnvelope request, ConnectionToClient client) throws Exception {
        requireUser(client);
        try (Connection db = openConnection()) {
            ArrayList<Integer> ids = new ArrayList<>();
            for (Resource resource : new ResourceDao(db).findAvailable()) {
                ids.add(resource.getId());
            }
            log(client, "READ available resources: " + ids.size());
            return MessageEnvelope.ok(request, ids);
        }
    }

    private MessageEnvelope handleReservePackage(MessageEnvelope request, ConnectionToClient client) throws Exception {
        int userId = requireRole(client, UserRole.Dispatcher);
        Messages.ReserveRequest reserve = request.payloadAs(Messages.ReserveRequest.class);
        try (Connection db = openConnection()) {
            AuditController audit = auditController(db, client);
            ReservationController reservation = new ReservationController(
                    new TaskDao(db), new ResourceDao(db),
                    id -> true,                       // role already checked above
                    audit::recordReservation,
                    this::broadcastChanges);

            boolean ok = reservation.reserve(userId, reserve.taskId(), reserve.resourceIds());
            log(client, "RESERVE task " + reserve.taskId() + " " + reserve.resourceIds()
                    + (ok ? " -> WON" : " -> CONFLICT"));
            return ok
                    ? MessageEnvelope.ok(request, Boolean.TRUE)
                    : MessageEnvelope.conflict(request, "Reservation conflict: resources taken or task not Ready");
        }
    }

    // ------------------------------------------------------------------
    // Task completion and cancellation (TaskController)
    // ------------------------------------------------------------------

    private MessageEnvelope handleCompleteTask(MessageEnvelope request, ConnectionToClient client) throws Exception {
        int userId = requireRole(client, UserRole.FieldCommander);
        int taskId = request.payloadAs(Integer.class);
        try (Connection db = openConnection()) {
            TaskController.CompletionResult result =
                    taskController(db, client).completeTask(userId, taskId);
            log(client, "COMPLETE task " + taskId + " -> " + result);
            return switch (result) {
                case MISSING_USAGE_DATA -> MessageEnvelope.badRequest(request, "Complete all usage data before completing the task");
                case COMPLETED -> MessageEnvelope.ok(request, null);
                case NOT_FOUND -> MessageEnvelope.notFound(request, "Task " + taskId + " not found");
                case NOT_ACTIVE -> MessageEnvelope.conflict(request, "Task " + taskId + " is not Active");
                case NOT_AUTHORIZED -> MessageEnvelope.badRequest(request,
                        "Only the Field Commander assigned to task " + taskId + " may complete it");
            };
        }
    }

    private MessageEnvelope handleCountCancellation(MessageEnvelope request, ConnectionToClient client) throws Exception {
        int userId = requireRole(client, UserRole.Dispatcher);
        int taskId = request.payloadAs(Integer.class);
        try (Connection db = openConnection()) {
            int count = taskController(db, client).countCancellation(userId, taskId);
            return MessageEnvelope.ok(request, count);
        }
    }

    private MessageEnvelope handleCancelTask(MessageEnvelope request, ConnectionToClient client) throws Exception {
        int userId = requireRole(client, UserRole.Dispatcher);
        int taskId = request.payloadAs(Integer.class);
        try (Connection db = openConnection()) {
            int cancelled = taskController(db, client).cancelTask(userId, taskId);
            log(client, "CANCEL task " + taskId + " -> " + cancelled + " task(s) cancelled");
            return MessageEnvelope.ok(request, cancelled);
        }
    }

    // ------------------------------------------------------------------
    // Audit log (AuditController)
    // ------------------------------------------------------------------

    private MessageEnvelope handleGetAuditLog(MessageEnvelope request, ConnectionToClient client) throws Exception {
        int userId = requireUser(client);
        Integer limit = request.payloadAs(Integer.class);
        try (Connection db = openConnection()) {
            List<AuditLogEntry> entries = auditController(db, client)
                    .getRecentEntries(userId, limit == null ? 100 : limit);
            return MessageEnvelope.ok(request, MessageEnvelope.serializableList(entries));
        }
    }

    // ------------------------------------------------------------------
    // Helpers
    // ------------------------------------------------------------------

    // Each request uses its own connection (closed by try-with-resources).
    private Connection openConnection() throws SQLException {
        return DriverManager.getConnection(
                DatabaseConfig.getUrl(), DatabaseConfig.getUser(), DatabaseConfig.getPassword());
    }

    private TaskController taskController(Connection db, ConnectionToClient client) {
        return new TaskController(
                new TaskDao(db), new ResourceDao(db), auditController(db, client),
                id -> hasRole(client, UserRole.Dispatcher),
                this::broadcastChanges);
    }

    private AuditController auditController(Connection db, ConnectionToClient client) {
        return new AuditController(new AuditLogDao(db),
                id -> hasRole(client, UserRole.Administrator));
    }

    private int requireUser(ConnectionToClient client) {
        Object userId = client.getInfo(USER_ID);
        if (userId == null) {
            throw new SecurityException("Please log in first");
        }
        return (Integer) userId;
    }

    private int requireRole(ConnectionToClient client, UserRole role) {
        int userId = requireUser(client);
        if (!hasRole(client, role)) {
            throw new SecurityException("This action requires the " + role + " role");
        }
        return userId;
    }

    private boolean hasRole(ConnectionToClient client, UserRole role) {
        return client.getInfo(ROLE) == role;
    }

    // Observer: after a commit, every connected client is told to refresh.
    private void broadcastChanges() {
        int delivered = getSessionManager().broadcast(MessageEnvelope.push(Messages.TASKS_UPDATED, null));
        getSessionManager().broadcast(MessageEnvelope.push(Messages.RESOURCES_UPDATED, null));
        events.log("BROADCAST update to " + delivered + " client(s)");
    }

    private void log(ConnectionToClient client, String text) {
        String line = getSessionManager().getClientId(client) + ": " + text;
        System.out.println("[SERVER] " + line);
        events.log(line);
    }

    // ------------------------------------------------------------------
    // Connection life-cycle (for the server monitor)
    // ------------------------------------------------------------------

    @Override
    protected void onClientConnected(String clientId, ConnectionToClient client) {
        // Save the address now: after disconnect the socket is gone.
        String ip = client.getInetAddress().getHostAddress();
        String host = client.getInetAddress().getHostName();
        client.setInfo(ADDRESS, ip);
        events.clientConnected(clientId, ip, host);
        events.log(clientId + " CONNECTED from " + host + " (" + ip + ")");
    }

    @Override
    protected void onClientDisconnected(String clientId, ConnectionToClient client, String reason) {
        events.clientDisconnected(clientId);
        events.log(clientId + " DISCONNECTED (" + reason + ")");
    }

    @Override
    protected void serverStarted() {
        reportScheduler.start();
        System.out.println("[SERVER] CrisisServer is listening on port " + getPort());
        events.log("Server listening on port " + getPort());
    }

    @Override
    protected void serverStopped() {
        reportScheduler.close();
        System.out.println("[SERVER] CrisisServer stopped listening.");
        events.log("Server stopped");
    }

    // ------------------------------------------------------------------
    // Entry point
    // ------------------------------------------------------------------

    public static void main(String[] args) {
        int port = args.length > 0 ? Integer.parseInt(args[0]) : DEFAULT_PORT;

        // Check MySQL before listening, so a wrong password fails fast and clearly.
        try (Connection db = DriverManager.getConnection(
                DatabaseConfig.getUrl(), DatabaseConfig.getUser(), DatabaseConfig.getPassword())) {
            System.out.println("[DB] Connected to MySQL: " + db.getMetaData().getURL());
        } catch (SQLException e) {
            System.err.println("[DB] ERROR: could not connect to " + DatabaseConfig.getUrl());
            System.err.println("[DB] Details: " + e.getMessage());
            return;
        }

        CrisisServer server = new CrisisServer(port);
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            try {
                server.close();
            } catch (Exception ignored) {
            }
        }));

        try {
            server.listen();
        } catch (Exception e) {
            System.err.println("[SERVER] Failed to start on port " + port + ": " + e.getMessage());
        }
    }
    // Update resource operational status.
    private MessageEnvelope handleUpdateResourceStatus(
            MessageEnvelope request,
            ConnectionToClient client) throws Exception {

        int userId = requireRole(
                client, UserRole.LogisticsOfficer);

        Messages.UpdateStatusRequest data =
                request.payloadAs(
                        Messages.UpdateStatusRequest.class);

        try (Connection db = openConnection()) {

            ResourceController controller =
                    new ResourceController(new ResourceDao(db));

            controller.updateStatus(
                    userId, data.id(), data.status());

        } catch (IllegalArgumentException | IllegalStateException e) {

            log(client, "UPDATE RESOURCE FAILED: " + e.getMessage());

            return MessageEnvelope.badRequest(
                    request, e.getMessage());
        }

        log(client, "UPDATE RESOURCE " + data.id()
                + " -> " + data.status());

        broadcastChanges();

        return MessageEnvelope.ok(request, null);
    }

    // Transfer equipment between stations.
    private MessageEnvelope handleMoveEquipment(
            MessageEnvelope request,
            ConnectionToClient client) throws Exception {

        int userId = requireRole(
                client, UserRole.LogisticsOfficer);

        Messages.MoveEquipmentRequest data =
                request.payloadAs(
                        Messages.MoveEquipmentRequest.class);

        try (Connection db = openConnection()) {

            ResourceController controller =
                    new ResourceController(new ResourceDao(db));

            controller.moveEquipment(
                    userId, data.id(), data.stationId());

        } catch (IllegalArgumentException | IllegalStateException e) {

            log(client, "MOVE EQUIPMENT FAILED: " + e.getMessage());

            return MessageEnvelope.badRequest(
                    request, e.getMessage());
        }

        log(client, "MOVE EQUIPMENT " + data.id()
                + " -> Station " + data.stationId());

        broadcastChanges();

        return MessageEnvelope.ok(request, null);
    }

    // Update crew member availability.
    private MessageEnvelope handleStartShift(
            MessageEnvelope request,
            ConnectionToClient client) throws Exception {

        int userId = requireUser(client);

        // Verify the user's role.
        if (!hasRole(client, UserRole.FieldCrewMember)
                && !hasRole(client, UserRole.FieldCommander)) {

            throw new SecurityException(
                    "Not authorized to update shift availability");
        }

        Messages.StartShiftRequest data =
                request.payloadAs(
                        Messages.StartShiftRequest.class);

        try (Connection db = openConnection()) {

            ResourceController controller =
                    new ResourceController(new ResourceDao(db));

            controller.startShift(
                    userId, data.id(), data.available());

        } catch (IllegalArgumentException | IllegalStateException e) {

            log(client, "START SHIFT FAILED: " + e.getMessage());

            return MessageEnvelope.badRequest(
                    request, e.getMessage());
        }

        log(client, "UPDATE CREW " + data.id()
                + " Availability: " + data.available());

        broadcastChanges();

        return MessageEnvelope.ok(request, null);
    }

    // Report a resource failure.
    private MessageEnvelope handleReportFailure(
            MessageEnvelope request,
            ConnectionToClient client) throws Exception {

        int userId = requireUser(client);

        // UPDATED: Allow crew members and field commanders.
        if (!hasRole(client, UserRole.FieldCrewMember)
                && !hasRole(client, UserRole.FieldCommander)) {

            throw new SecurityException(
                    "Not authorized to report equipment failure");
        }

        Integer id = request.payloadAs(Integer.class);

        if (id == null) {
            return MessageEnvelope.badRequest(
                    request, "Resource ID is required");
        }

        Integer taskId;

        try (Connection db = openConnection()) {

            ResourceController controller =
                    new ResourceController(new ResourceDao(db));

            // UPDATED: Receive the affected task ID.
            taskId = controller.reportFailure(userId, id);

        } catch (IllegalArgumentException | IllegalStateException e) {

            log(client, "REPORT FAILURE REJECTED: " + e.getMessage());

            return MessageEnvelope.badRequest(
                    request, e.getMessage());
        }

        log(client, "RESOURCE FAILURE " + id);

        broadcastChanges();

        // UPDATED: Identify tasks requiring replacement equipment.
        if (taskId != null) {

            getSessionManager().sendToGroup(
                    "dispatchers",
                    MessageEnvelope.push(
                            Messages.EQUIPMENT_FAILURE,
                            new Messages.EquipmentFailureNotification(
                                    taskId, id)
                    )
            );

            log(client, "REPLACEMENT REQUIRED: Task "
                    + taskId + ", Equipment " + id);
        }

        return MessageEnvelope.ok(request, null);
    }
    private MessageEnvelope handleGetAllEquipment(
            MessageEnvelope request,
            ConnectionToClient client) throws Exception {

        requireRole(client, UserRole.LogisticsOfficer);

        try (Connection db = openConnection()) {

            ResourceController controller =
                    new ResourceController(new ResourceDao(db));

            List<Equipment> equipment =
                    controller.getAllEquipment();

            log(client, "READ equipment: " + equipment.size());

            return MessageEnvelope.ok(
                    request,
                    MessageEnvelope.serializableList(equipment));
        }
    }
    private MessageEnvelope handleOpenEvent(
            MessageEnvelope request,
            ConnectionToClient client) throws Exception {

        int userId = requireRole(client, UserRole.Dispatcher);

        Messages.OpenEventRequest data =
                request.payloadAs(Messages.OpenEventRequest.class);

        try (Connection db = openConnection()) {

            EventController controller = new EventController(db);

            Event event = controller.openEvent(
                    userId,
                    data.name(),
                    data.type(),
                    data.location()
            );

            log(client, "OPEN event " + event.getId());

            broadcastChanges();

            return MessageEnvelope.ok(request, event.getId());

        } catch (IllegalArgumentException | IllegalStateException e) {

            return MessageEnvelope.badRequest(
                    request, e.getMessage());
        }
    }
    private MessageEnvelope handleCancelEvent(
            MessageEnvelope request,
            ConnectionToClient client) throws Exception {

        int userId = requireRole(client, UserRole.Dispatcher);

        int eventId = request.payloadAs(Integer.class);

        try (Connection db = openConnection()) {

            EventController controller = new EventController(db);

            controller.cancelEvent(userId, eventId);

            log(client, "CANCEL event " + eventId);

            broadcastChanges();

            return MessageEnvelope.ok(request, null);

        } catch (IllegalArgumentException | IllegalStateException e) {

            return MessageEnvelope.badRequest(
                    request, e.getMessage());
        }
    }
    private MessageEnvelope handleCloseEvent(
            MessageEnvelope request,
            ConnectionToClient client) throws Exception {

        int userId = requireRole(client, UserRole.Dispatcher);

        int eventId = request.payloadAs(Integer.class);

        try (Connection db = openConnection()) {

            EventController controller = new EventController(db);

            boolean closed = controller.closeEvent(userId, eventId);

            if (closed) {

                log(client, "CLOSE event " + eventId);

                broadcastChanges();

            } else {

                log(client, "CLOSE event " + eventId + " DENIED");
            }

            return MessageEnvelope.ok(request, closed);

        } catch (IllegalArgumentException | IllegalStateException e) {

            log(client, "CLOSE event " + eventId
                    + " FAILED: " + e.getMessage());

            return MessageEnvelope.badRequest(
                    request, e.getMessage());
        }
    }
    private MessageEnvelope handleGetEventStatus(
            MessageEnvelope request,
            ConnectionToClient client) throws Exception {

        requireUser(client);

        int eventId = request.payloadAs(Integer.class);

        try (Connection db = openConnection()) {

            EventController controller = new EventController(db);

            String status = controller.getStatus(eventId);

            log(client, "READ event " + eventId + ": " + status);

            return MessageEnvelope.ok(request, status);

        } catch (IllegalArgumentException | IllegalStateException e) {

            return MessageEnvelope.badRequest(
                    request, e.getMessage());
        }
    }
    private MessageEnvelope handleUpdateEquipment(
            MessageEnvelope request,
            ConnectionToClient client) throws Exception {

        int userId = requireRole(
                client, UserRole.LogisticsOfficer);

        Messages.UpdateEquipmentRequest data =
                request.payloadAs(
                        Messages.UpdateEquipmentRequest.class);

        try (Connection db = openConnection()) {

            ResourceController controller =
                    new ResourceController(new ResourceDao(db));

            boolean updated = controller.updateEquipment(
                    userId,
                    data.id(),
                    data.status(),
                    data.stationId(),
                    data.expectedVersion()
            );

            if (!updated) {

                log(client, "UPDATE equipment "
                        + data.id() + " -> CONFLICT");

                return MessageEnvelope.conflict(
                        request,
                        "Update conflict: equipment changed "
                                + "or is no longer available for editing"
                );
            }

            log(client, "UPDATE equipment "
                    + data.id() + " -> SUCCESS");

            broadcastChanges();

            return MessageEnvelope.ok(request, null);

        } catch (IllegalArgumentException e) {

            return MessageEnvelope.badRequest(
                    request, e.getMessage());
        }
    }
    private MessageEnvelope handleGetEventsByCommander(
            MessageEnvelope request,
            ConnectionToClient client) throws Exception {

        requireRole(client, UserRole.Dispatcher);

        int commanderId = request.payloadAs(Integer.class);

        try (Connection db = openConnection()) {

            EventController controller = new EventController(db);

            List<Integer> eventIds =
                    controller.findEventsByCommander(commanderId);

            return MessageEnvelope.ok(
                    request, new ArrayList<>(eventIds));

        } catch (IllegalArgumentException | IllegalStateException e) {

            return MessageEnvelope.badRequest(
                    request, e.getMessage());
        }
    }

    private MessageEnvelope handleUpdateUsage(
            MessageEnvelope request,
            ConnectionToClient client) throws Exception {

        int userId = requireRole(client, UserRole.FieldCommander);

        Messages.UpdateUsageRequest data =
                request.payloadAs(Messages.UpdateUsageRequest.class);

        if (data == null || data.usageHours() == null
                || data.consumableCost() == null) {
            return MessageEnvelope.badRequest(
                    request, "Usage details are required");
        }

        try (Connection db = openConnection()) {

            ResourceController controller =
                    new ResourceController(new ResourceDao(db));

            controller.updateUsage(
                    userId,
                    data.taskId(),
                    data.usageId(),
                    data.usageHours(),
                    data.consumableCost());

        } catch (IllegalArgumentException | IllegalStateException e) {

            log(client, "UPDATE USAGE FAILED: " + e.getMessage());

            return MessageEnvelope.badRequest(request, e.getMessage());
        }

        log(client, "UPDATE USAGE " + data.usageId()
                + " for task " + data.taskId());

        broadcastChanges();

        return MessageEnvelope.ok(request, null);
    }

    private MessageEnvelope handleGetUsageByTask(
            MessageEnvelope request,
            ConnectionToClient client) throws Exception {

        int userId = requireRole(
                client, UserRole.FieldCommander);

        Integer taskId = request.payloadAs(Integer.class);

        if (taskId == null || taskId <= 0) {
            return MessageEnvelope.badRequest(
                    request, "Invalid task ID");
        }

        try (Connection db = openConnection()) {

            ResourceController controller =
                    new ResourceController(new ResourceDao(db));

            List<String> records =
                    controller.findUsageByTask(userId, taskId);

            return MessageEnvelope.ok(
                    request, new ArrayList<>(records));

        } catch (IllegalArgumentException | IllegalStateException e) {

            return MessageEnvelope.badRequest(
                    request, e.getMessage());
        }
    }
}
