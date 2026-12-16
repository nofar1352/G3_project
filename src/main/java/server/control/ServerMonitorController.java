package server.control;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Keeps the client connections and the activity log that the monitor screen shows. */
public class ServerMonitorController implements ServerEvents {

    private static final String CONNECTED = " | CONNECTED";
    private static final String DISCONNECTED = " | DISCONNECTED";

    // Client ID -> "ID | IP | host name | status".
    private final Map<String, String> clients = new LinkedHashMap<>();
    private final List<String> logs = new ArrayList<>();

    private Runnable onUpdate = () -> { };

    @Override
    public synchronized void clientConnected(String clientId, String ip, String hostName) {
        clients.put(clientId, clientId + " | " + ip + " | " + hostName + CONNECTED);
        onUpdate.run();
    }

    @Override
    public synchronized void clientDisconnected(String clientId) {
        clients.computeIfPresent(clientId, (id, line) -> line.replace(CONNECTED, DISCONNECTED));
        onUpdate.run();
    }

    @Override
    public synchronized void log(String line) {
        logs.add(line);
        onUpdate.run();
    }

    public synchronized List<String> getClients() {
        return new ArrayList<>(clients.values());
    }

    public synchronized List<String> getLogs() {
        return new ArrayList<>(logs);
    }

    public synchronized void setOnUpdate(Runnable onUpdate) {
        this.onUpdate = onUpdate;
    }
}
