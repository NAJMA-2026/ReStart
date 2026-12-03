package restart.model;

public class HelpTicket {
    public String id;
    public String nric;
    public String requesterName;
    public String category;
    public String locationText;
    public double lat;
    public double lng;
    public int volunteersNeeded;
    public long createdEpochMinutes;
    public String status; // OPEN, ACCEPTED, DECLINED

    public HelpTicket(String id, String nric, String requesterName, String category,
                      String locationText, double lat, double lng,
                      int volunteersNeeded, long createdEpochMinutes, String status) {
        this.id = id;
        this.nric = nric;
        this.requesterName = requesterName;
        this.category = category;
        this.locationText = locationText;
        this.lat = lat;
        this.lng = lng;
        this.volunteersNeeded = volunteersNeeded;
        this.createdEpochMinutes = createdEpochMinutes;
        this.status = status;
    }
}