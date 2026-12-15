package server.control;

import common.entity.*;
import java.util.*;
import java.util.function.ToDoubleBiFunction;

public class ClosestAvailableStrategy extends AllocationStrategy {
    private final ToDoubleBiFunction<Task, Resource> distance;

    // Integration supplies actual geographic distance from the event to the resource.
    public ClosestAvailableStrategy(ToDoubleBiFunction<Task, Resource> distance) {
        this.distance = Objects.requireNonNull(distance);
    }

    @Override
    public List<Integer> selectResources(Task task, List<Resource> candidates) {
        Objects.requireNonNull(task);
        Objects.requireNonNull(candidates);
        if (task.getStatus() != TaskStatus.Ready || task.getResourcePackage() == null) {
            return List.of();
        }

        // Available candidates with a known distance, closest first.
        Map<Integer, Resource> unique = new HashMap<>();
        Map<Integer, Double> distances = new HashMap<>();
        for (Resource resource : candidates) {
            if (resource == null || !resource.isAvailable()) {
                continue;
            }
            double d = distance.applyAsDouble(task, resource);
            if (!Double.isFinite(d) || d < 0) {
                continue;
            }
            unique.putIfAbsent(resource.getId(), resource);
            distances.putIfAbsent(resource.getId(), d);
        }
        List<Resource> ordered = new ArrayList<>(unique.values());
        ordered.sort(Comparator
                .comparingDouble((Resource r) -> distances.get(r.getId()))
                .thenComparingInt(Resource::getId));

        // The closest unused resource for every requirement.
        List<Resource> selected = new ArrayList<>();
        Set<Integer> used = new HashSet<>();
        for (String requirement : task.getResourcePackage().getRequirements()) {
            Resource match = null;
            for (Resource r : ordered) {
                String type = r instanceof CrewMember c ? c.getCrewRole().name()
                        : r instanceof Equipment e ? e.getEquipmentType().name()
                        : "";
                if (!used.contains(r.getId()) && requirement.equals(type)) {
                    match = r;
                    break;
                }
            }
            if (match == null) {
                return List.of();
            }
            used.add(match.getId());
            selected.add(match);
        }

        if (!task.getResourcePackage().matches(selected)) {
            return List.of();
        }
        return selected.stream().map(Resource::getId).toList();
    }
}
