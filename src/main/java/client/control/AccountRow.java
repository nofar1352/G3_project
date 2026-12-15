package client.control;

/** One user account for the Administrator screen. crewMemberId is null for office roles. */
public record AccountRow(int id, String username, String role, Integer crewMemberId) {
}
