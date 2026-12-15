package client.control;

import java.util.List;

/**
 * Observer interface: what TaskClientController needs from the Field Commander screen.
 * Defined in client.control and implemented by client.boundary.FieldCommanderView,
 * so the dependency points only from boundary to control (no package cycle).
 */
public interface FieldCommanderDisplay {

    void setBusy(boolean busy);

    void showCompletionSuccess(String message);

    void showCompletionError(String message);

    void showTasksUpdated();

    void showUsageRecords(List<String> records);

    void showUsageSuccess(String message);
}
