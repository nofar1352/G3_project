package server.dao;

import java.sql.*;
import java.util.Objects;

public class GeographicDistanceDao {

    private final Connection connection;

    public GeographicDistanceDao(Connection connection) {
        this.connection = Objects.requireNonNull(connection);
    }

    public double[] findEventCoordinates(int taskId) {

        String sql = """
                SELECT el.latitude, el.longitude
                FROM tasks t
                JOIN event_locations el ON el.eventId = t.eventId
                WHERE t.id = ?
                """;

        return findCoordinates(sql, taskId);
    }

    public double[] findStationCoordinates(int stationId) {

        String sql = """
                SELECT latitude, longitude
                FROM stations
                WHERE id = ?
                """;

        return findCoordinates(sql, stationId);
    }

    private double[] findCoordinates(String sql, int id) {

        try (PreparedStatement p = connection.prepareStatement(sql)) {

            p.setInt(1, id);

            try (ResultSet r = p.executeQuery()) {

                if (!r.next()) {
                    return null;
                }

                return new double[]{
                        r.getDouble("latitude"),
                        r.getDouble("longitude")
                };
            }

        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
    }
}