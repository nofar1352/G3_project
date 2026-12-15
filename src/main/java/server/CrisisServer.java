package server;

import common.entity.CrewMember;
import common.entity.Equipment;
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
import server.control.AccountController;
import server.control.AllocationController;
import server.control.AuditController;
import server.control.ClosestAvailableStrategy;
import server.control.GeographicDistance;
import server.control.HistoryController;
import server.control.MonthlyReportScheduler;
import server.control.ReportController;
import server.control.ReservationController;
import server.control.ResourceController;
import server.control.ServerEvents;
import server.control.TaskController;
import server.control.TaskPlanningController;
import server.dao.AuditLogDao;
import server.dao.DatabaseConfig;
import server.dao.EventDao;
import server.dao.GeographicDistanceDao;
import server.dao.HistoryDao;
import server.dao.ReportDao;
import server.dao.ResourceDao;
import server.dao.TaskDao;
import server.dao.UserAccountDao;

import java.io.Serializable;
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

    // Group of the logged-in dispatchers (they get equipment failure alerts).
    private static final String DISPATCHERS = "dispatchers";

    private final MonthlyReportScheduler reportScheduler = new MonthlyReportScheduler();
    private volatile ServerEvents events = new ServerEvents() { };

    public CrisisServer(int port) {
        super(port);
        registerHandlers();
    }

    public void setServerEvents(ServerEvents events) {
        this.events = Objects.requireNonNull(events);
    }

    // ------------------------------------------------------------------
    // Handler registration
    // ------------------------------------------------------------------

    private void registerHandlers() {
        registerHandler(Messages.LIST_REPORTS, admin((db, userId, request) ->
                new ArrayList<>(new ReportController(new ReportDao(db)).getReportNames(UserRole.Administrator))));
        registerHandler(Messages.VIEW_REPORT, admin((db, userId, request) -> {
            Messages.ReportRequest data = request.payloadAs(Messages.ReportRequest.class);
            return new ReportController(new ReportDao(db)).view(UserRole.Administrator, data.name(), data.month());
        }));
        registerHandler(Messages.LIST_ACCOUNTS, admin((db, userId, request) ->
                new AccountController(db).listAccounts(UserRole.Administrator)));
        registerHandler(Messages.SAVE_ACCOUNT, admin((db, userId, request) ->
                new AccountController(db).saveAccount(UserRole.Administrator, userId,
                        request.payloadAs(Messages.AccountRequest.class))));
        registerHandler(Messages.LOAD_INITIAL_DATA, admin((db, userId, request) -> {
            new AuthenticationController(db).loadInitialDataJson(userId, request.payloadAs(String.class));
            broadcastChanges();
            return null;
        }));
        registerHandler(Messages.GET_EVENT_HISTORY, admin((db, userId, request) ->
                new HistoryController(new HistoryDao(db))
                        .getHistory(UserRole.Administrator, request.payloadAs(Integer.class))));
        registerHandler(Messages.LIST_EVENTS, secured((request, client) -> {
            requireUser(client);
            return inDatabase(request, client, db -> new ArrayList<>(
                    new HistoryController(new HistoryDao(db)).listEvents(
                            (UserRole) client.getInfo(ROLE), request.payloadAs(Messages.EventFilter.class))));
        }));
        registerHandler(Messages.GET_MY_EVENTS, secured((request, client) -> {
            int userId = requireUser(client);
            return inDatabase(request, client, db -> {
                Integer crewMemberId = new UserAccountDao(db).findCrewMemberId(userId);
                if (crewMemberId == null) {
                    throw new SecurityException("Your account is not linked to a crew member");
                }
                return new ArrayList<>(new EventController(db).findEventsByCrewMember(crewMemberId));
            });
        }));
        registerHandler(Messages.GET_ALL_CREW, withRole(UserRole.LogisticsOfficer, (db, userId, request) ->
                new ArrayList<>(resources(db).getAllCrewMembers())));
        registerHandler(Messages.UPDATE_CREW_AVAILABILITY, withRole(UserRole.LogisticsOfficer, (db, userId, request) -> {
            Messages.StartShiftRequest data = request.payloadAs(Messages.StartShiftRequest.class);
            resources(db).updateCrewAvailability(userId, data.id(), data.available());
            broadcastChanges();
            return null;
        }));
        registerHandler(Messages.GET_AVAILABLE_DETAILS, dispatcher((db, userId, request) -> {
            ArrayList<String> details = new ArrayList<>();
            for (Resource resource : new ResourceDao(db).findAvailable()) {
                details.add(describe(resource));
            }
            return details;
        }));
        registerHandler(Messages.CREATE_TASK, dispatcher((db, userId, request) -> {
            Messages.CreateTaskRequest data = request.payloadAs(Messages.CreateTaskRequest.class);
            return planning(db).createTask(userId, data.eventId(), data.name(),
                    java.time.Duration.ofMinutes(data.estimatedMinutes()),
                    data.requirements(), data.predecessorIds());
        }));
        registerHandler(Messages.CHANGE_DEPENDENCIES, dispatcher((db, userId, request) -> {
            Messages.DependenciesRequest data = request.payloadAs(Messages.DependenciesRequest.class);
            return planning(db).changeDependencies(userId, data.taskId(), data.predecessorIds()).name();
        }));
        registerHandler(Messages.ALLOCATE_PACKAGE, secured(this::handleAllocatePackage));
        registerHandler(Messages.REPLACE_RESOURCE, secured(this::handleReplaceResource));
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

    // A request that needs a role and one database connection, and returns a payload.
    private interface DatabaseRequest {
        Serializable run(Connection db, int userId, MessageEnvelope request) throws Exception;
    }

    private interface DatabaseAction {
        Serializable run(Connection db) throws Exception;
    }

    private interface DatabaseReply {
        MessageEnvelope run(Connection db) throws Exception;
    }

    private interface DatabaseUpdate {
        void run(Connection db) throws Exception;
    }

    private RequestHandler admin(DatabaseRequest action) {
        return withRole(UserRole.Administrator, action);
    }

    private RequestHandler dispatcher(DatabaseRequest action) {
        return withRole(UserRole.Dispatcher, action);
    }

    private RequestHandler withRole(UserRole role, DatabaseRequest action) {
        return secured((request, client) -> {
            int userId = requireRole(client, role);
            return inDatabase(request, client, db -> action.run(db, userId, request));
        });
    }

    // Opens a connection for one request and returns the answer of the action.
    // Rejected input (IllegalArgument / IllegalState) becomes a clear BAD_REQUEST answer.
    private MessageEnvelope reply(MessageEnvelope request, ConnectionToClient client,
                                  DatabaseReply action) throws Exception {
        try (Connection db = openConnection()) {
            return action.run(db);
        } catch (IllegalArgumentException | IllegalStateException e) {
            log(client, request.getAction() + " REJECTED: " + e.getMessage());
            return MessageEnvelope.badRequest(request, e.getMessage());
        }
    }

    // An action that returns a payload.
    private MessageEnvelope inDatabase(MessageEnvelope request, ConnectionToClient client,
                                       DatabaseAction action) throws Exception {
        return reply(request, client, db -> {
            Serializable result = action.run(db);
            log(client, request.getAction() + " OK");
            return MessageEnvelope.ok(request, result);
        });
    }

    // An action that changes data: if it succeeds, it is logged and all clients refresh.
    private MessageEnvelope update(MessageEnvelope request, ConnectionToClient client,
                                   String logText, DatabaseUpdate action) throws Exception {
        return reply(request, client, db -> {
            action.run(db);
            log(client, logText);
            broadcastChanges();
            return MessageEnvelope.ok(request, null);
        });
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

    private MessageEnvelope handleLogin(MessageEnvelope request, ConnectionToClient client) throws Exception {
        Messages.LoginRequest login = request.payloadAs(Messages.LoginRequest.class);
        clearSession(client);

        try (Connection db = openConnection()) {
            UserAccount user = new AuthenticationController(db).authenticate(login.username(), login.password());
            if (user == null) {
                log(client, "LOGIN failed for " + login.username());
                return MessageEnvelope.badRequest(request, "Wrong username or password");
            }

            client.setInfo(USER_ID, user.getId());
            client.setInfo(ROLE, user.getRole());
            if (user.getRole() == UserRole.Dispatcher) {
                getSessionManager().joinGroup(DISPATCHERS, client);
            }
            log(client, "LOGIN " + user.getUsername() + " as " + user.getRole());
            return MessageEnvelope.ok(request, new Messages.LoginResponse(user.getId(), user.getRole()));
        }
    }

    private MessageEnvelope handleLogout(MessageEnvelope request, ConnectionToClient client) {
        log(client, "LOGOUT");
        clearSession(client);
        return MessageEnvelope.ok(request, null);
    }

    private void clearSession(ConnectionToClient client) {
        getSessionManager().leaveGroup(DISPATCHERS, client);
        client.setInfo(USER_ID, null);
        client.setInfo(ROLE, null);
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
            ReservationController reservation = reservationController(db, client);

            boolean ok = reservation.reserve(userId, reserve.taskId(), reserve.resourceIds());
            log(client, "RESERVE task " + reserve.taskId() + " " + reserve.resourceIds()
                    + (ok ? " -> WON" : " -> CONFLICT"));
            return okOrConflict(request, ok, "Reservation conflict: resources taken or task not Ready");
        }
    }

    private MessageEnvelope handleAllocatePackage(MessageEnvelope request, ConnectionToClient client) throws Exception {
        int userId = requireRole(client, UserRole.Dispatcher);
        Messages.AllocateRequest data = request.payloadAs(Messages.AllocateRequest.class);
        try (Connection db = openConnection()) {
            TaskDao taskDao = new TaskDao(db);
            AllocationController allocation = new AllocationController(
                    new ClosestAvailableStrategy(new GeographicDistance(new GeographicDistanceDao(db))),
                    taskDao::findById,
                    new ResourceDao(db)::findAvailable,
                    reservationController(db, client));
            boolean ok = allocation.allocate(userId, data.taskId(), data.criterion());
            log(client, "ALLOCATE task " + data.taskId() + (ok ? " -> DONE" : " -> NOT POSSIBLE"));
            return okOrConflict(request, ok, "Automatic allocation failed: the task is not Ready, "
                            + "a required resource is not available, or a location has no coordinates");
        }
    }

    private MessageEnvelope handleReplaceResource(MessageEnvelope request, ConnectionToClient client) throws Exception {
        int userId = requireRole(client, UserRole.Dispatcher);
        Messages.ReplaceRequest data = request.payloadAs(Messages.ReplaceRequest.class);
        try (Connection db = openConnection()) {
            boolean ok = reservationController(db, client).replaceResource(
                    userId, data.taskId(), data.failedResourceId(), data.replacementId());
            log(client, "REPLACE " + data.failedResourceId() + " by " + data.replacementId()
                    + " in task " + data.taskId() + (ok ? " -> DONE" : " -> REJECTED"));
            return okOrConflict(request, ok, "Replacement rejected: choose available equipment "
                            + "of the same type, for equipment that failed in an Active task");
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
                case MISSING_USAGE_DATA -> MessageEnvelope.badRequest(request,
                        "Complete all usage data before completing the task");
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
    // Resources and equipment (ResourceController)
    // ------------------------------------------------------------------

    private MessageEnvelope handleGetAllEquipment(MessageEnvelope request, ConnectionToClient client) throws Exception {
        requireRole(client, UserRole.LogisticsOfficer);
        try (Connection db = openConnection()) {
            List<Equipment> equipment = resources(db).getAllEquipment();
            log(client, "READ equipment: " + equipment.size());
            return MessageEnvelope.ok(request, MessageEnvelope.serializableList(equipment));
        }
    }

    private MessageEnvelope handleUpdateResourceStatus(MessageEnvelope request, ConnectionToClient client) throws Exception {
        int userId = requireRole(client, UserRole.LogisticsOfficer);
        Messages.UpdateStatusRequest data = request.payloadAs(Messages.UpdateStatusRequest.class);
        return update(request, client, "UPDATE RESOURCE " + data.id() + " -> " + data.status(),
                db -> resources(db).updateStatus(userId, data.id(), data.status()));
    }

    // Transfer equipment between stations.
    private MessageEnvelope handleMoveEquipment(MessageEnvelope request, ConnectionToClient client) throws Exception {
        int userId = requireRole(client, UserRole.LogisticsOfficer);
        Messages.MoveEquipmentRequest data = request.payloadAs(Messages.MoveEquipmentRequest.class);
        return update(request, client, "MOVE EQUIPMENT " + data.id() + " -> Station " + data.stationId(),
                db -> resources(db).moveEquipment(userId, data.id(), data.stationId()));
    }

    // Saves only if the version did not change since the client loaded the equipment.
    private MessageEnvelope handleUpdateEquipment(MessageEnvelope request, ConnectionToClient client) throws Exception {
        int userId = requireRole(client, UserRole.LogisticsOfficer);
        Messages.UpdateEquipmentRequest data = request.payloadAs(Messages.UpdateEquipmentRequest.class);
        return reply(request, client, db -> {
            boolean updated = resources(db).updateEquipment(
                    userId, data.id(), data.status(), data.stationId(), data.expectedVersion());
            log(client, "UPDATE equipment " + data.id() + (updated ? " -> SUCCESS" : " -> CONFLICT"));
            if (!updated) {
                return MessageEnvelope.conflict(request,
                        "Update conflict: equipment changed or is no longer available for editing");
            }
            broadcastChanges();
            return MessageEnvelope.ok(request, null);
        });
    }

    // A crew member starts or ends a shift.
    private MessageEnvelope handleStartShift(MessageEnvelope request, ConnectionToClient client) throws Exception {
        int userId = requireFieldUser(client, "Not authorized to update shift availability");
        Messages.StartShiftRequest data = request.payloadAs(Messages.StartShiftRequest.class);
        return update(request, client, "UPDATE CREW " + data.id() + " Availability: " + data.available(),
                db -> resources(db).startShift(userId, data.id(), data.available()));
    }

    private MessageEnvelope handleReportFailure(MessageEnvelope request, ConnectionToClient client) throws Exception {
        int userId = requireFieldUser(client, "Not authorized to report equipment failure");
        Integer id = request.payloadAs(Integer.class);
        if (id == null) {
            return MessageEnvelope.badRequest(request, "Resource ID is required");
        }
        return reply(request, client, db -> {
            Integer taskId = resources(db).reportFailure(userId, id);
            log(client, "RESOURCE FAILURE " + id);
            broadcastChanges();

            // The equipment was in use: the dispatchers must choose a replacement.
            if (taskId != null) {
                getSessionManager().sendToGroup(DISPATCHERS, MessageEnvelope.push(
                        Messages.EQUIPMENT_FAILURE, new Messages.EquipmentFailureNotification(taskId, id)));
                log(client, "REPLACEMENT REQUIRED: Task " + taskId + ", Equipment " + id);
            }
            return MessageEnvelope.ok(request, null);
        });
    }

    private MessageEnvelope handleUpdateUsage(MessageEnvelope request, ConnectionToClient client) throws Exception {
        int userId = requireRole(client, UserRole.FieldCommander);
        Messages.UpdateUsageRequest data = request.payloadAs(Messages.UpdateUsageRequest.class);
        if (data == null || data.usageHours() == null || data.consumableCost() == null) {
            return MessageEnvelope.badRequest(request, "Usage details are required");
        }
        return update(request, client, "UPDATE USAGE " + data.usageId() + " for task " + data.taskId(),
                db -> resources(db).updateUsage(
                        userId, data.taskId(), data.usageId(), data.usageHours(), data.consumableCost()));
    }

    private MessageEnvelope handleGetUsageByTask(MessageEnvelope request, ConnectionToClient client) throws Exception {
        int userId = requireRole(client, UserRole.FieldCommander);
        Integer taskId = request.payloadAs(Integer.class);
        if (taskId == null || taskId <= 0) {
            return MessageEnvelope.badRequest(request, "Invalid task ID");
        }
        return inDatabase(request, client,
                db -> new ArrayList<>(resources(db).findUsageByTask(userId, taskId)));
    }

    // ------------------------------------------------------------------
    // Events (EventController)
    // ------------------------------------------------------------------

    private MessageEnvelope handleOpenEvent(MessageEnvelope request, ConnectionToClient client) throws Exception {
        int userId = requireRole(client, UserRole.Dispatcher);
        Messages.OpenEventRequest data = request.payloadAs(Messages.OpenEventRequest.class);
        return reply(request, client, db -> {
            Event event = new EventController(db).openEvent(userId, data.name(), data.type(),
                    data.location(), data.latitude(), data.longitude());
            log(client, "OPEN event " + event.getId());
            broadcastChanges();
            return MessageEnvelope.ok(request, event.getId());
        });
    }

    private MessageEnvelope handleCancelEvent(MessageEnvelope request, ConnectionToClient client) throws Exception {
        int userId = requireRole(client, UserRole.Dispatcher);
        int eventId = request.payloadAs(Integer.class);
        return update(request, client, "CANCEL event " + eventId,
                db -> new EventController(db).cancelEvent(userId, eventId));
    }

    private MessageEnvelope handleCloseEvent(MessageEnvelope request, ConnectionToClient client) throws Exception {
        int userId = requireRole(client, UserRole.Dispatcher);
        int eventId = request.payloadAs(Integer.class);
        return reply(request, client, db -> {
            boolean closed = new EventController(db).closeEvent(userId, eventId);
            log(client, "CLOSE event " + eventId + (closed ? "" : " DENIED"));
            if (closed) {
                broadcastChanges();
            }
            return MessageEnvelope.ok(request, closed);
        });
    }

    private MessageEnvelope handleGetEventStatus(MessageEnvelope request, ConnectionToClient client) throws Exception {
        int userId = requireUser(client);
        int eventId = request.payloadAs(Integer.class);
        return inDatabase(request, client, db -> new EventController(db)
                .viewStatus(userId, (UserRole) client.getInfo(ROLE), eventId));
    }

    private MessageEnvelope handleGetEventsByCommander(MessageEnvelope request, ConnectionToClient client) throws Exception {
        requireRole(client, UserRole.Dispatcher);
        int commanderId = request.payloadAs(Integer.class);
        return inDatabase(request, client,
                db -> new ArrayList<>(new EventController(db).findEventsByCommander(commanderId)));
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
    private static Connection openConnection() throws SQLException {
        return DriverManager.getConnection(
                DatabaseConfig.getUrl(), DatabaseConfig.getUser(), DatabaseConfig.getPassword());
    }

    private static MessageEnvelope okOrConflict(MessageEnvelope request, boolean ok, String conflictText) {
        return ok ? MessageEnvelope.ok(request, Boolean.TRUE) : MessageEnvelope.conflict(request, conflictText);
    }

    private static ResourceController resources(Connection db) {
        return new ResourceController(new ResourceDao(db));
    }

    private ReservationController reservationController(Connection db, ConnectionToClient client) {
        return new ReservationController(
                new TaskDao(db), new ResourceDao(db),
                id -> hasRole(client, UserRole.Dispatcher),
                auditController(db, client)::recordReservation,
                this::broadcastChanges);
    }

    private TaskPlanningController planning(Connection db) {
        return new TaskPlanningController(
                new TaskDao(db), new EventDao(db),
                new AuditController(new AuditLogDao(db), id -> false),
                this::broadcastChanges);
    }

    private static String describe(Resource resource) {
        String type = resource instanceof CrewMember member
                ? member.getCrewRole() + " | " + member.getFullName()
                : resource instanceof Equipment equipment ? equipment.getEquipmentType().name() : "";
        return resource.getId() + " | " + type + " | Station " + resource.getCurrentStationId();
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

    // Field crew members and field commanders.
    private int requireFieldUser(ConnectionToClient client, String deniedText) {
        int userId = requireUser(client);
        if (!hasRole(client, UserRole.FieldCrewMember) && !hasRole(client, UserRole.FieldCommander)) {
            throw new SecurityException(deniedText);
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
        try (Connection db = openConnection()) {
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
}
