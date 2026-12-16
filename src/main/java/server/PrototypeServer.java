package server;

import common.entity.Equipment;
import common.protocol.Messages;
import il.ac.braude.ocsfplus.protocol.MessageEnvelope;
import il.ac.braude.ocsfplus.server.EnhancedServer;
import ocsf.server.ConnectionToClient;
import server.control.ServerEvents;
import server.dao.DatabaseConfig;
import server.dao.PrototypeEquipmentDao;

import java.io.IOException;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.List;
import java.util.Objects;

/**
 * Server of the Assignment 2 prototype: 1 server and 3 clients share the table
 * crisissync_proto.Equipment. Each request has its own JDBC connection, the version
 * column decides who wins a race, and every successful update is broadcast.
 */
public class PrototypeServer extends EnhancedServer {

    private final ServerEvents events;
    private volatile boolean restartNeeded;

    public PrototypeServer(int port, ServerEvents events) {
        super(port);
        this.events = Objects.requireNonNull(events);
        registerHandler(Messages.GET_ALL_EQUIPMENT, this::handleRead);
        registerHandler(Messages.UPDATE_EQUIPMENT, this::handleUpdate);
    }

    private MessageEnvelope handleRead(MessageEnvelope request, ConnectionToClient client) throws Exception {
        try (Connection db = openConnection()) {
            List<Equipment> equipment = new PrototypeEquipmentDao(db).findAll();
            log(client, "SELECT Equipment -> " + equipment.size() + " rows");
            return MessageEnvelope.ok(request, MessageEnvelope.serializableList(equipment));
        }
    }

    private MessageEnvelope handleUpdate(MessageEnvelope request, ConnectionToClient client) throws Exception {
        Messages.UpdateEquipmentRequest data = request.payloadAs(Messages.UpdateEquipmentRequest.class);
        if (data.status() == null || data.stationId() <= 0) {
            return MessageEnvelope.badRequest(request, "Select a status and a positive station ID");
        }
        String update = "UPDATE Equipment " + data.id() + " -> " + data.status()
                + ", station " + data.stationId() + " (expected version " + data.expectedVersion() + ")";
        log(client, "REQUEST " + update);

        boolean updated;
        try (Connection db = openConnection()) {
            updated = new PrototypeEquipmentDao(db).update(
                    data.id(), data.status(), data.stationId(), data.expectedVersion());
        }
        if (!updated) {
            log(client, "BLOCKED - CONFLICT: " + update);
            return MessageEnvelope.conflict(request, "CONFLICT: equipment " + data.id()
                    + " was updated by another client or is not Available. The table shows the current data.");
        }
        log(client, "WON: " + update);
        int delivered = getSessionManager().broadcast(MessageEnvelope.push(Messages.RESOURCES_UPDATED, null));
        events.log("BROADCAST update to " + delivered + " client(s)");
        return MessageEnvelope.ok(request, null);
    }

    private Connection openConnection() throws SQLException {
        return DriverManager.getConnection(DatabaseConfig.getUrl(),
                DatabaseConfig.getUser(), DatabaseConfig.getPassword());
    }

    private void log(ConnectionToClient client, String text) {
        events.log(getSessionManager().getClientId(client) + ": " + text);
    }

    @Override
    protected void onClientConnected(String clientId, ConnectionToClient client) {
        String ip = client.getInetAddress().getHostAddress();
        String host = client.getInetAddress().getHostName();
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
        events.log("Server listening on port " + getPort());
    }

    // OCSF stops accepting clients when one of them leaves in the middle of connecting.
    // It calls this method, and then serverStopped, where the server starts listening again.
    @Override
    protected void listeningException(Throwable exception) {
        events.log("A client failed to connect: " + exception.getMessage());
        restartNeeded = true;
    }

    @Override
    protected void serverStopped() {
        if (restartNeeded) {
            restartNeeded = false;
            try {
                listen();
            } catch (IOException e) {
                events.log("Server stopped listening: " + e.getMessage());
            }
        }
    }
}
