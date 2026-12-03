package restart.model;

public class RouteHazard {
    public String id;
    public String roadName;
    public double lat;
    public double lng;
    public String hazardType;
    public String status; // OBSTRUCTED, CLEARING, CLEARED
    public String notes;

    public RouteHazard(String id, String roadName, double lat, double lng,
                       String hazardType, String status, String notes) {
        this.id = id;
        this.roadName = roadName;
        this.lat = lat;
        this.lng = lng;
        this.hazardType = hazardType;
        this.status = status;
        this.notes = notes;
    }
}