package common.entity;

import java.time.*;
import java.util.*;

public class CrewMember extends Resource {

    private String fullName;
    private CrewRole crewRole;

    // Shift availability, independent of the reservation status.
    private ResourceStatus availability;

    public CrewMember(int id, int currentStationId,
                      ResourceStatus status, int version,
                      String fullName, CrewRole crewRole,
                      ResourceStatus availability) {

        super(id, currentStationId, status, version);

        this.fullName = Objects.requireNonNull(fullName, "fullName");
        this.crewRole = Objects.requireNonNull(crewRole, "crewRole");

        setAvailability(availability);
    }

    public String getFullName() {
        return fullName;
    }

    public void setFullName(String value) {
        this.fullName = Objects.requireNonNull(value, "fullName");
    }

    public CrewRole getCrewRole() {
        return crewRole;
    }

    public void setCrewRole(CrewRole value) {
        this.crewRole = Objects.requireNonNull(value, "crewRole");
    }

    public ResourceStatus getAvailability() {
        return availability;
    }

    public void setAvailability(ResourceStatus value) {
        Objects.requireNonNull(value, "availability");

        // Shift availability supports only Available and Unavailable.
        if (value != ResourceStatus.Available
                && value != ResourceStatus.Unavailable) {
            throw new IllegalArgumentException(
                    "Crew availability must be Available or Unavailable");
        }

        this.availability = value;
    }

    @Override
    public boolean isAvailable() {
        // A crew member must be on shift and available for reservation.
        return super.isAvailable()
                && availability == ResourceStatus.Available;
    }
}