package common.entity;

import java.time.*;
import java.util.*;

public class CrewMember extends Resource {
    private String fullName;
    private CrewRole crewRole;
    private ResourceStatus availability;

    public CrewMember(int id, int currentStationId, ResourceStatus status, int version, String fullName, CrewRole crewRole, ResourceStatus availability) {
        super(id, currentStationId, status, version);
        this.fullName = Objects.requireNonNull(fullName, "fullName");
        this.crewRole = Objects.requireNonNull(crewRole, "crewRole");
        this.availability = Objects.requireNonNull(availability, "availability");
    }
    public String getFullName() { return fullName; }
    public void setFullName(String value) { this.fullName = Objects.requireNonNull(value, "fullName"); }
    public CrewRole getCrewRole() { return crewRole; }
    public void setCrewRole(CrewRole value) { this.crewRole = Objects.requireNonNull(value, "crewRole"); }
    public ResourceStatus getAvailability() { return availability; }
    public void setAvailability(ResourceStatus value) { this.availability = Objects.requireNonNull(value, "availability"); }
    @Override public boolean isAvailable() { return super.isAvailable() && availability==ResourceStatus.Available; }
}
