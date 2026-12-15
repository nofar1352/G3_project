package server.control;

/**
 * Lets a monitor screen (ServerMonitorController) follow what happens in the server.
 * All methods are optional. Defined here, not in CrisisServer, so that
 * server.control does not depend on the server package (no package cycle).
 */
public interface ServerEvents {

    default void clientConnected(String clientId, String ip, String hostName) { }

    default void clientDisconnected(String clientId) { }

    default void log(String line) { }
}
