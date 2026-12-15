package common.entity;

import java.util.*;

public class ResourcePackage {
    private int taskId;
    private List<String> requirements;

    public ResourcePackage(int taskId, List<String> requirements) {
        this.taskId = taskId;
        this.requirements = validated(requirements);
    }

    public int getTaskId() {
        return taskId;
    }

    public void setTaskId(int value) {
        this.taskId = value;
    }

    public List<String> getRequirements() {
        return Collections.unmodifiableList(requirements);
    }

    public void setRequirements(List<String> value) {
        this.requirements = validated(value);
    }

    private static List<String> validated(List<String> values) {
        List<String> copy = List.copyOf(values);
        Set<String> allowed = new HashSet<>();
        for (CrewRole role : CrewRole.values()) {
            allowed.add(role.name());
        }
        for (EquipmentType type : EquipmentType.values()) {
            allowed.add(type.name());
        }
        if (!allowed.containsAll(copy)
                || Collections.frequency(copy, CrewRole.FieldCommander.name()) != 1) {
            throw new IllegalArgumentException(
                    "Package must contain known resource types and exactly one FieldCommander");
        }
        return new ArrayList<>(copy);
    }

    // True if the resources are exactly the required ones: no more and no less.
    public boolean matches(List<Resource> resources) {
        if (resources == null || resources.stream().anyMatch(Objects::isNull)) {
            return false;
        }
        if (resources.stream().map(Resource::getId).distinct().count() != resources.size()) {
            return false;
        }

        Map<String, Long> actual = new HashMap<>();
        for (Resource r : resources) {
            String key = r instanceof CrewMember c ? c.getCrewRole().name()
                    : r instanceof Equipment e ? e.getEquipmentType().name()
                    : "";
            actual.merge(key, 1L, Long::sum);
        }

        Map<String, Long> expected = new HashMap<>();
        for (String key : requirements) {
            expected.merge(key, 1L, Long::sum);
        }
        return expected.equals(actual) && actual.getOrDefault("FieldCommander", 0L) == 1L;
    }
}
