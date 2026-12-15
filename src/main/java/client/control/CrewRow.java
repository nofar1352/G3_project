package client.control;

/** One crew member for the Logistics Officer screen: plain values only. */
public record CrewRow(int id, String name, String role, int stationId, String status, String availability) {
}
