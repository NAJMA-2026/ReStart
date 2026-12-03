package restart.service;

public class GeoService {
    private static final double EARTH_RADIUS_KM = 6371.0;

    public static double haversineKm(double lat1, double lon1, double lat2, double lon2) {
        double dLat = Math.toRadians(lat2 - lat1);
        double dLon = Math.toRadians(lon2 - lon1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(dLon / 2) * Math.sin(dLon / 2);
        double c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
        return Math.round(EARTH_RADIUS_KM * c * 100.0) / 100.0;
    }

    // Distance from a point P to segment AB in approximate km
    public static double pointToSegmentKm(double px, double py, double ax, double ay, double bx, double by) {
        double abx = bx - ax;
        double aby = by - ay;
        double apx = px - ax;
        double apy = py - ay;
        double abLenSq = abx * abx + aby * aby;
        double t = abLenSq == 0 ? 0 : Math.max(0, Math.min(1, (apx * abx + apy * aby) / abLenSq));
        double closestX = ax + t * abx;
        double closestY = ay + t * aby;
        return haversineKm(px, py, closestX, closestY);
    }
}