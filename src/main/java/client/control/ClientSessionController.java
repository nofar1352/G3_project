package client.control;

import client.CrisisClient;
import javafx.application.Platform;

import java.io.IOException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.function.Consumer;

/** Connects to the server and disconnects. */
public class ClientSessionController {

    private volatile CrisisClient client;

    private Runnable onConnected = () -> { };
    private Consumer<String> onError = message -> { };

    // The callbacks run on the JavaFX Application Thread.
    public void connect(String host, int port) {
        disconnect();
        CrisisClient newClient = new CrisisClient(host, port);
        client = newClient;
        newClient.setOnDisconnected(reason -> fail(newClient, reason));

        // Connecting may take time, so it does not run on the JavaFX thread.
        CompletableFuture.runAsync(() -> open(newClient))
                .whenComplete((ignored, error) -> {
                    if (error != null) {
                        fail(newClient, messageOf(error));
                    } else {
                        Platform.runLater(onConnected);
                    }
                });
    }

    private static void open(CrisisClient newClient) {
        try {
            newClient.connect();
        } catch (IOException e) {
            throw new IllegalStateException("Connection failed: " + e.getMessage(), e);
        }
    }

    // Server not found, or connection lost. Old clients are ignored.
    private void fail(CrisisClient failedClient, String reason) {
        Platform.runLater(() -> {
            if (client == failedClient) {
                disconnect();
                onError.accept(reason);
            }
        });
    }

    public void disconnect() {
        CrisisClient current = client;
        client = null;
        if (current != null) {
            current.disconnect();
        }
    }

    public CrisisClient getClient() {
        return client;
    }

    public void setOnConnected(Runnable callback) {
        onConnected = callback;
    }

    public void setOnError(Consumer<String> callback) {
        onError = callback;
    }

    // Turns a failed request into a message a user can read.
    static String messageOf(Throwable error) {
        return causeOf(error).getMessage();
    }

    // The real error, without the wrapper that CompletableFuture adds.
    static Throwable causeOf(Throwable error) {
        Throwable cause = error;
        while (cause instanceof CompletionException && cause.getCause() != null) {
            cause = cause.getCause();
        }
        return cause;
    }
}
