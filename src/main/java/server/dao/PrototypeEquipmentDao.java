package server.dao;

import common.entity.Equipment;
import common.entity.EquipmentType;
import common.entity.ResourceStatus;

import java.sql.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** Table Equipment of the schema crisissync_proto (Assignment 2 prototype). */
public class PrototypeEquipmentDao {

    private final Connection connection;

    public PrototypeEquipmentDao(Connection connection) {
        this.connection = Objects.requireNonNull(connection);
    }

    public List<Equipment> findAll() throws SQLException {
        try (PreparedStatement p = connection.prepareStatement(
                "SELECT * FROM Equipment ORDER BY equipment_id");
             ResultSet r = p.executeQuery()) {
            List<Equipment> equipment = new ArrayList<>();
            while (r.next()) {
                equipment.add(new Equipment(
                        r.getInt("equipment_id"),
                        r.getInt("current_station_id"),
                        ResourceStatus.valueOf(r.getString("status")),
                        r.getInt("version"),
                        EquipmentType.valueOf(r.getString("equipment_type")),
                        r.getInt("engine_hours"),
                        r.getObject("last_status_update", LocalDateTime.class)));
            }
            return equipment;
        }
    }

    /**
     * Optimistic locking: one atomic UPDATE that succeeds only if the row still has
     * the version the client saw. Reserving also needs the item to be Available.
     * False means that another client changed the item first.
     */
    public boolean update(int id, ResourceStatus status, int stationId, int expectedVersion) throws SQLException {
        String sql = "UPDATE Equipment SET status = ?, current_station_id = ?, "
                + "last_status_update = NOW(), version = version + 1 "
                + "WHERE equipment_id = ? AND version = ?"
                + (status == ResourceStatus.Reserved ? " AND status = 'Available'" : "");
        try (PreparedStatement p = connection.prepareStatement(sql)) {
            p.setString(1, status.name());
            p.setInt(2, stationId);
            p.setInt(3, id);
            p.setInt(4, expectedVersion);
            return p.executeUpdate() == 1;
        }
    }
}
