package server.control;

import java.util.ArrayList;
import java.util.List;

public class ServerMonitorController
        implements ServerEvents {

    private final List<String> clients;
    private final List<String> logs;

    private Runnable onUpdate = () -> {};

    public ServerMonitorController() {

        clients = new ArrayList<>();
        logs = new ArrayList<>();
    }

    public synchronized void trackConnection(String client) {

        clients.add(client + " | CONNECTED");

        onUpdate.run();
    }

    public synchronized void trackDisconnection(String client) {

        for (int i = 0; i < clients.size(); i++) {

            String current = clients.get(i);

            if (current.equals(client + " | CONNECTED")
                    || current.startsWith(client + " | ")
                    && current.endsWith(" | CONNECTED")) {

                clients.set(i, current.substring(
                        0, current.lastIndexOf(" | "))
                        + " | DISCONNECTED");
            }
        }

        onUpdate.run();
    }

    public synchronized void logConflict(int taskId) {

        log("CONFLICT: Task " + taskId);
    }

    @Override
    public synchronized void clientConnected(
            String clientId, String ip, String hostName) {

        trackConnection(
                clientId + " | " + ip + " | " + hostName);
    }

    @Override
    public synchronized void clientDisconnected(String clientId) {

        trackDisconnection(clientId);
    }

    @Override
    public synchronized void log(String line) {

        logs.add(line);

        onUpdate.run();
    }

    public synchronized List<String> getClients() {

        return new ArrayList<>(clients);
    }

    public synchronized List<String> getLogs() {

        return new ArrayList<>(logs);
    }

    public synchronized void setOnUpdate(Runnable onUpdate) {

        this.onUpdate = onUpdate;
    }

    // Demonstration of a settlement that the external system rejects.
    public void simulateSettlementRejection(boolean reject) {
        SettlementAdapter.setRejectionSimulated(reject);
        log("Settlement system simulation: " + (reject ? "REJECT" : "APPROVE"));
    }
}
