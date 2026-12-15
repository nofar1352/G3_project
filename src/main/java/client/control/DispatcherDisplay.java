package client.control;

import java.util.List;
import java.util.function.IntConsumer;

/**
 * Observer interface: what the client controllers need from the Dispatcher screen.
 * Defined in client.control and implemented by client.boundary.DispatcherView,
 * so the dependency points only from boundary to control (no package cycle).
 */
public interface DispatcherDisplay {

    void showResult(boolean success);

    void showError(String message);

    void showConflict(String message);

    // Each line starts with the resource ID: "301 | Ambulance | Station 1".
    void showAvailableResources(List<String> resources);

    void showAvailabilityError(String message);

    void connectCancellation(IntConsumer countRequest, IntConsumer cancelRequest);

    void confirmCancellation(int count);

    void showCancellationError(String message);

    void showEquipmentFailure(int taskId, int equipmentId);

    void showReplacementDone();
}
