package restart.model;

public class PpsShelter {
    public String id;
    public String name;
    public double lat;
    public double lng;
    public int maxCapacity;
    public String pastYears;
    public String picPhone;

    public PpsShelter(String id, String name, double lat, double lng,
                      int maxCapacity, String pastYears, String picPhone) {
        this.id = id;
        this.name = name;
        this.lat = lat;
        this.lng = lng;
        this.maxCapacity = maxCapacity;
        this.pastYears = pastYears;
        this.picPhone = picPhone;
    }
}