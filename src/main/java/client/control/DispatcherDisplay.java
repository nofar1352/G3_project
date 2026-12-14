package client.control;

import java.util.List;

public interface DispatcherDisplay {

    void showResult(boolean success);

    void showError(String message);

    void showConflict(String message);

    void showAvailableResources(List<Integer> ids);

    void showAvailabilityError(String message);

    void confirmCancellation(int count);
}