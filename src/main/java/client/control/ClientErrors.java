package client.control;

import java.util.concurrent.CompletionException;

/** Turns a failed request into a message a user can read. */
final class ClientErrors {

    private ClientErrors() {
    }

    static String messageOf(Throwable error) {
        Throwable cause = error;
        while (cause instanceof CompletionException && cause.getCause() != null) {
            cause = cause.getCause();
        }
        return cause.getMessage() == null ? "Request failed" : cause.getMessage();
    }
}
