package server.control;

import common.entity.Task;
import common.entity.Resource;
import server.dao.GeographicDistanceDao;

import java.util.Objects;
import java.util.function.ToDoubleBiFunction;

public class GeographicDistance
        implements ToDoubleBiFunction<Task, Resource> {

    private static final double EARTH_RADIUS_KM = 6371.0;

    private final GeographicDistanceDao distanceDao;

    public GeographicDistance(GeographicDistanceDao distanceDao) {
        this.distanceDao = Objects.requireNonNull(distanceDao);
    }

    @Override
    public double applyAsDouble(Task task, Resource resource) {

        double[] event = distanceDao.findEventCoordinates(task.getId());

        double[] station = distanceDao.findStationCoordinates(
                resource.getCurrentStationId());

        if (event == null || station == null) {
            return Double.POSITIVE_INFINITY;
        }

        return calculateDistance(
                event[0], event[1],
                station[0], station[1]
        );
    }

    public static double calculateDistance(
            double lat1, double lon1,
            double lat2, double lon2) {

        double deltaLat = Math.toRadians(lat2 - lat1);
        double deltaLon = Math.toRadians(lon2 - lon1);

        double a =
                Math.pow(Math.sin(deltaLat / 2), 2)
                        + Math.cos(Math.toRadians(lat1))
                        * Math.cos(Math.toRadians(lat2))
                        * Math.pow(Math.sin(deltaLon / 2), 2);

        a = Math.max(0.0, Math.min(1.0, a));

        double c = 2 * Math.atan2(
                Math.sqrt(a),
                Math.sqrt(1 - a)
        );

        return EARTH_RADIUS_KM * c;
    }
}