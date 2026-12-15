package server.control;

import common.entity.*;

import java.util.*;
import java.util.function.*;

/** Automatic allocation: chooses a package with the strategy and reserves it. */
public class AllocationController {

    private AllocationStrategy strategy;
    private final IntFunction<Task> loadTask;
    private final Supplier<List<Resource>> available;
    private final ReservationController reservation;

    public AllocationController(AllocationStrategy strategy,
                                IntFunction<Task> loadTask,
                                Supplier<List<Resource>> available,
                                ReservationController reservation) {
        this.strategy = Objects.requireNonNull(strategy);
        this.loadTask = Objects.requireNonNull(loadTask);
        this.available = Objects.requireNonNull(available);
        this.reservation = Objects.requireNonNull(reservation);
    }

    // The first attempt and up to two alternatives, if another dispatcher took a resource first.
    public boolean allocate(int userId, int taskId, String criterion) {
        if (!"closest".equalsIgnoreCase(criterion)) {
            return false;
        }

        Set<List<Integer>> attempted = new HashSet<>();

        for (int attempt = 0; attempt < 3; attempt++) {
            Task task = loadTask.apply(taskId);
            if (task == null || task.getStatus() != TaskStatus.Ready) {
                return false;
            }

            List<Resource> candidates = new ArrayList<>(available.get());
            List<Integer> ids = strategy.selectResources(task, candidates);

            // The same package failed before: look for one without one of its resources.
            if (attempted.contains(ids)) {
                for (int id : ids) {
                    List<Resource> alternative = new ArrayList<>(candidates);
                    alternative.removeIf(r -> r.getId() == id);
                    List<Integer> next = strategy.selectResources(task, alternative);
                    if (!next.isEmpty() && !attempted.contains(next)) {
                        ids = next;
                        break;
                    }
                }
            }

            if (ids.isEmpty() || !attempted.add(List.copyOf(ids))) {
                return false;
            }
            if (reservation.reserve(userId, taskId, ids)) {
                return true;
            }
        }
        return false;
    }
}
