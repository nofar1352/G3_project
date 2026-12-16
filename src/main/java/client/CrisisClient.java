package client;

import common.entity.Equipment;
import common.entity.ResourceStatus;
import common.protocol.Messages;
import il.ac.braude.ocsfplus.client.EnhancedClient;
import il.ac.braude.ocsfplus.protocol.MessageEnvelope;
import il.ac.braude.ocsfplus.protocol.ResponseStatus;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * OCSF client. Host and port come from the connection screen. Every request is
 * asynchronous, and a rejected request becomes a ServerRejectedException.
 */
public class CrisisClient extends EnhancedClient {

    public static class ServerRejectedException extends RuntimeException {

        public ServerRejectedException(String message) {
            super(message);
        }
    }

    /** Another client changed the item first (race condition). */
    public static class ConflictException extends ServerRejectedException {

        public ConflictException(String message) {
            super(message);
        }
    }

    public CrisisClient(String host, int port) {
        super(host, port);
    }

    @SuppressWarnings("unchecked")
    public CompletableFuture<List<Equipment>> getAllEquipment() {
        return request(Messages.GET_ALL_EQUIPMENT, null)
                .thenApply(response -> (List<Equipment>) response.payloadAs(ArrayList.class));
    }

    public CompletableFuture<Void> updateEquipment(
            int id, ResourceStatus status, int stationId, int expectedVersion) {
        return request(Messages.UPDATE_EQUIPMENT,
                new Messages.UpdateEquipmentRequest(id, status, stationId, expectedVersion))
                .thenApply(response -> null);
    }

    // Live synchronization: called when the server reports a change made by any client.
    public void onResourcesUpdated(Runnable listener) {
        onPush(Messages.RESOURCES_UPDATED, envelope -> listener.run());
    }

    private CompletableFuture<MessageEnvelope> request(Messages action, Serializable payload) {
        return sendRequest(action, payload).thenApply(response -> {
            if (response.getStatus() == ResponseStatus.CONFLICT) {
                throw new ConflictException(response.getErrorMessage());
            }
            if (!response.isOk()) {
                throw new ServerRejectedException(response.getErrorMessage());
            }
            return response;
        });
    }
}
