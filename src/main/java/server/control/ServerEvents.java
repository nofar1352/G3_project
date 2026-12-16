package server.control;

/** Lets the monitor follow what happens in the server. */
public interface ServerEvents {

    void clientConnected(String clientId, String ip, String hostName);

    void clientDisconnected(String clientId);

    void log(String line);
}
