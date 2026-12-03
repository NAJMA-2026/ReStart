package restart.service;

import restart.model.*;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

public class DataStore {
    private final Path dataDir = Paths.get("data");
    private final Path usersFile = dataDir.resolve("users.txt");
    private final Path ticketsFile = dataDir.resolve("tickets.txt");
    private final Path amberFile = dataDir.resolve("amber.txt");
    private final Path routesFile = dataDir.resolve("routes.txt");

    public final Map<String, UserProfile> users = new LinkedHashMap<>();
    public final List<RouteHazard> routes = new ArrayList<>();
    public final List<PpsShelter> ppsShelters = new ArrayList<>();
    public final List<AmberAlert> amberAlerts = new ArrayList<>();
    public final List<HelpTicket> tickets = new ArrayList<>();

    public synchronized void init() throws IOException {
        Files.createDirectories(dataDir);
        seedDefaults();
        loadUsers();
        loadRoutes();
        loadAmber();
        loadTickets();
    }

    private void seedDefaults() {
        ppsShelters.clear();
        ppsShelters.add(new PpsShelter("PPS-1", "PPS Dewan Komuniti Wangsa Maju", 3.2045, 101.7324, 450, "2021, 2023", "03-4149 2210"));
        ppsShelters.add(new PpsShelter("PPS-2", "SK Taman Sri Rampai Relief Hall", 3.1972, 101.7379, 320, "2022", "03-4142 8819"));
        ppsShelters.add(new PpsShelter("PPS-3", "Balai Raya Kampung Baru", 3.1626, 101.7071, 280, "2021, 2024", "03-2691 5504"));
        ppsShelters.add(new PpsShelter("PPS-4", "Dewan Serbaguna Setiawangsa", 3.1916, 101.7438, 500, "2023, 2024", "03-4256 1092"));

        if (!Files.exists(routesFile)) {
            routes.clear();
            routes.add(new RouteHazard("R-1", "Jalan Tun Razak (Near Titiwangsa)", 3.1720, 101.7010, "Flash Flood", "OBSTRUCTED", "Water depth ~0.6m; light vehicles advised to detour."));
            routes.add(new RouteHazard("R-2", "MRR2 Ampang Corridor", 3.1530, 101.7610, "Fallen Tree", "CLEARING", "One lane open; municipal crew clearing branches."));
            routes.add(new RouteHazard("R-3", "Jalan Kuching Link", 3.1685, 101.6880, "Landslide / Debris", "CLEARED", "Slope stabilized and road reopened."));
            saveRoutes();
        }

        if (!Files.exists(amberFile)) {
            amberAlerts.clear();
            amberAlerts.add(new AmberAlert("AMB-1", "520410-14-1102", "Elderly living alone", "Insulin & drinking water", 3.1445, 101.6915));
            amberAlerts.add(new AmberAlert("AMB-2", "940812-10-5520", "Single mother with infant", "Infant formula & dry clothes", 3.1330, 101.6810));
            saveAmber();
        }

        if (!Files.exists(ticketsFile)) {
            long nowMin = System.currentTimeMillis() / 60000L;
            tickets.clear();
            tickets.add(new HelpTicket("TKT-101", "990101-14-5678", "Aiman Hakim", "Send water and food to my residence", "Lorong Haji Taib, KL", 3.1580, 101.6985, 2, nowMin - 35, "OPEN"));
            tickets.add(new HelpTicket("TKT-102", "880505-08-2211", "Siti Nurhaliza", "Urgent evacuation involving elderly and children", "Kg Baru, KL", 3.1620, 101.7060, 3, nowMin - 65, "OPEN"));
            saveTickets();
        }
    }

    public synchronized void saveUsers() {
        List<String> lines = new ArrayList<>();
        for (UserProfile u : users.values()) {
            lines.add(String.join("||",
                    esc(u.nric), esc(u.role), esc(u.name), esc(u.address), esc(u.emergencyContact),
                    String.valueOf(u.familyCount), esc(u.familyDetails), esc(u.bloodType), esc(u.allergies),
                    String.valueOf(u.okuStatus), esc(u.okuRegistration), esc(u.medicationIntake),
                    esc(u.medicationSchedule), String.valueOf(u.lat), String.valueOf(u.lng),
                    String.valueOf(u.termsAccepted)
            ));
        }
        writeLines(usersFile, lines);
    }

    private void loadUsers() {
        users.clear();
        for (String line : readLines(usersFile)) {
            String[] p = line.split("\\|\\|", -1);
            if (p.length >= 16) {
                UserProfile u = new UserProfile();
                u.nric = unesc(p[0]);
                u.role = unesc(p[1]);
                u.name = unesc(p[2]);
                u.address = unesc(p[3]);
                u.emergencyContact = unesc(p[4]);
                u.familyCount = parseIntSafe(p[5], 0);
                u.familyDetails = unesc(p[6]);
                u.bloodType = unesc(p[7]);
                u.allergies = unesc(p[8]);
                u.okuStatus = Boolean.parseBoolean(p[9]);
                u.okuRegistration = unesc(p[10]);
                u.medicationIntake = unesc(p[11]);
                u.medicationSchedule = unesc(p[12]);
                u.lat = parseDoubleSafe(p[13], 3.1390);
                u.lng = parseDoubleSafe(p[14], 101.6869);
                u.termsAccepted = Boolean.parseBoolean(p[15]);
                users.put(u.nric + ":" + u.role, u);
            }
        }
    }

    public synchronized void saveRoutes() {
        List<String> lines = new ArrayList<>();
        for (RouteHazard r : routes) {
            lines.add(String.join("||", esc(r.id), esc(r.roadName), String.valueOf(r.lat),
                    String.valueOf(r.lng), esc(r.hazardType), esc(r.status), esc(r.notes)));
        }
        writeLines(routesFile, lines);
    }

    private void loadRoutes() {
        if (!Files.exists(routesFile)) return;
        routes.clear();
        for (String line : readLines(routesFile)) {
            String[] p = line.split("\\|\\|", -1);
            if (p.length >= 7) {
                routes.add(new RouteHazard(unesc(p[0]), unesc(p[1]),
                        parseDoubleSafe(p[2], 3.139), parseDoubleSafe(p[3], 101.6869),
                        unesc(p[4]), unesc(p[5]), unesc(p[6])));
            }
        }
    }

    public synchronized void saveAmber() {
        List<String> lines = new ArrayList<>();
        for (AmberAlert a : amberAlerts) {
            lines.add(String.join("||", esc(a.id), esc(a.nric), esc(a.riskCategory),
                    esc(a.needs), String.valueOf(a.lat), String.valueOf(a.lng)));
        }
        writeLines(amberFile, lines);
    }

    private void loadAmber() {
        if (!Files.exists(amberFile)) return;
        amberAlerts.clear();
        for (String line : readLines(amberFile)) {
            String[] p = line.split("\\|\\|", -1);
            if (p.length >= 6) {
                amberAlerts.add(new AmberAlert(unesc(p[0]), unesc(p[1]), unesc(p[2]),
                        unesc(p[3]), parseDoubleSafe(p[4], 3.139), parseDoubleSafe(p[5], 101.6869)));
            }
        }
    }

    public synchronized void saveTickets() {
        List<String> lines = new ArrayList<>();
        for (HelpTicket t : tickets) {
            lines.add(String.join("||", esc(t.id), esc(t.nric), esc(t.requesterName), esc(t.category),
                    esc(t.locationText), String.valueOf(t.lat), String.valueOf(t.lng),
                    String.valueOf(t.volunteersNeeded), String.valueOf(t.createdEpochMinutes), esc(t.status)));
        }
        writeLines(ticketsFile, lines);
    }

    private void loadTickets() {
        if (!Files.exists(ticketsFile)) return;
        tickets.clear();
        for (String line : readLines(ticketsFile)) {
            String[] p = line.split("\\|\\|", -1);
            if (p.length >= 10) {
                tickets.add(new HelpTicket(unesc(p[0]), unesc(p[1]), unesc(p[2]), unesc(p[3]),
                        unesc(p[4]), parseDoubleSafe(p[5], 3.139), parseDoubleSafe(p[6], 101.6869),
                        parseIntSafe(p[7], 1), parseLongSafe(p[8], System.currentTimeMillis() / 60000L), unesc(p[9])));
            }
        }
    }

    private List<String> readLines(Path file) {
        if (!Files.exists(file)) return Collections.emptyList();
        try {
            return Files.readAllLines(file, StandardCharsets.UTF_8);
        } catch (IOException e) {
            return Collections.emptyList();
        }
    }

    private void writeLines(Path file, List<String> lines) {
        try {
            Files.write(file, lines, StandardCharsets.UTF_8);
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    private String esc(String s) {
        return (s == null ? "" : s).replace("\\", "\\\\").replace("\n", " ").replace("\r", " ");
    }

    private String unesc(String s) {
        return (s == null ? "" : s).replace("\\\\", "\\");
    }

    private int parseIntSafe(String s, int def) {
        try { return Integer.parseInt(s.trim()); } catch (Exception e) { return def; }
    }

    private long parseLongSafe(String s, long def) {
        try { return Long.parseLong(s.trim()); } catch (Exception e) { return def; }
    }

    private double parseDoubleSafe(String s, double def) {
        try { return Double.parseDouble(s.trim()); } catch (Exception e) { return def; }
    }
}