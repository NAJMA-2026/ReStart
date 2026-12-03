package restart.model;

public class AmberAlert {
    public String id;
    public String nric;
    public String riskCategory;
    public String needs;
    public double lat;
    public double lng;

    public AmberAlert(String id, String nric, String riskCategory,
                      String needs, double lat, double lng) {
        this.id = id;
        this.nric = nric;
        this.riskCategory = riskCategory;
        this.needs = needs;
        this.lat = lat;
        this.lng = lng;
    }
}