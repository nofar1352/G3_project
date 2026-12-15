package client.control;

import client.CrisisClient;
import javafx.application.Platform;
import common.entity.UserRole;

import java.io.IOException;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;

public class ClientSessionController {

    private String host;
    private int port;
    private volatile UserRole role;
    private volatile boolean connected;
    private volatile int userId = -1;

    private volatile CrisisClient client;

    private Consumer<Integer> onLoginSuccess = id -> {};
    private Consumer<String> onError = message -> {};

    public void connect(String host, int port) {

        if (host == null || host.isBlank()) {
            throw new IllegalArgumentException("Host is required");
        }

        if (port < 1 || port > 65535) {
            throw new IllegalArgumentException("Invalid port");
        }

        if (client != null) {
            disconnect();
        }

        this.host = host;
        this.port = port;
        this.connected = false;
        this.userId = -1;
        this.role = null;

        CrisisClient newClient = new CrisisClient(host, port);
        client = newClient;

        newClient.setOnDisconnected(message -> {

            if (client == newClient) {

                connected = false;
                userId = -1;
                role = null;

                Platform.runLater(() -> onError.accept(message));
            }
        });

        try {

            newClient.connect();
            connected = newClient.isConnected();

        } catch (IOException e) {

            connected = false;
            newClient.disconnect();

            throw new IllegalStateException(
                    "Connection failed: " + e.getMessage(), e);
        }
    }

    public void login(String username, String password) {

        CrisisClient currentClient = client;

        if (!connected || currentClient == null) {

            Platform.runLater(() ->
                    onError.accept("Not connected to server"));

            return;
        }

        userId = -1;
        role = null;

        CompletableFuture
                .supplyAsync(() ->
                        currentClient.login(username, password))
                .thenCompose(future -> future)
                .whenComplete((response, error) -> {

                    Platform.runLater(() -> {

                        if (client != currentClient || !connected) {
                            return;
                        }

                        if (error != null) {

                            Throwable cause = error.getCause() != null
                                    ? error.getCause() : error;

                            userId = -1;
                            role = null;

                            onError.accept(cause.getMessage());

                        } else {

                            userId = response.userId();
                            role = response.role();

                            onLoginSuccess.accept(userId);
                        }
                    });
                });
    }

    public void setOnLoginSuccess(Consumer<Integer> callback) {

        this.onLoginSuccess = callback;
    }

    public void setOnError(Consumer<String> callback) {

        this.onError = callback;
    }

    public CrisisClient getClient() {

        return client;
    }

    public boolean isConnected() {

        return connected;
    }

    public int getUserId() {

        return userId;
    }

    // For the screens, which do not use entities. Null when not logged in.
    public String getRoleName() {
        UserRole current = role;
        return current == null ? null : current.name();
    }

    public UserRole getRole() {

        return role;
    }

    public void disconnect() {

        CrisisClient currentClient = client;

        client = null;
        role = null;
        connected = false;
        userId = -1;

        if (currentClient != null) {

            currentClient.disconnect();
        }
    }
}