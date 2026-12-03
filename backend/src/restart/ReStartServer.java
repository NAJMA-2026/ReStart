package restart;

import com.sun.net.httpserver.Headers;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import restart.exception.ValidationException;
import restart.model.*;
import restart.service.DataStore;
import restart.service.GeoService;
import restart.service.StartAiService;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class ReStartServer {
    private static final DataStore store = new DataStore();
    private static final StartAiService startAi = new StartAiService();

    public static void main(String[] args) throws Exception {
        store.init();
        int port = Integer.parseInt(System.getenv().getOrDefault("PORT", "8080"));
        HttpServer server = HttpServer.create(new InetSocketAddress(port), 0);

        server.createContext("/api/login", ReStartServer::handleLogin);
        server.createContext("/api/profile", ReStartServer::handleProfile);
        server.createContext("/api/routes", ReStartServer::handleRoutes);
        server.createContext("/api/routes/status", ReStartServer::handleRouteStatus);
        server.createContext("/api/pps", ReStartServer::handlePps);
        server.createContext("/api/amber", ReStartServer::handleAmber);
        server.createContext("/api/tickets", ReStartServer::handleTickets);
        server.createContext("/api/tickets/respond", ReStartServer::handleTicketRespond);
        server.createContext("/api/lostfound", ReStartServer::handleLostFound);
        server.createContext("/api/startai", ReStartServer::handleStartAi);

        server.setExecutor(null);
        System.out.println("ReStart Java Backend running on port " + port);
        server.start();
    }

    private static void handleLogin(HttpExchange ex) throws IOException {
        if (handleCorsPreflight(ex)) return;
        if (!"POST".equalsIgnoreCase(ex.getRequestMethod())) {
            sendJson(ex, 405, "{\"ok\":false,\"error\":\"Method not allowed\"}");
            return;
        }
        try {
            String body = readBody(ex);
            String nric = extractJsonString(body, "nric").trim();
            String role = extractJsonString(body, "role").trim().toUpperCase();
            if (!isValidNric(nric)) {
                throw new ValidationException("Invalid NRIC format. Use YYMMDD-PB-#### or 12 digits (e.g. 990101-14-5678).");
            }
            if (!"CIVILIAN".equals(role) && !"VOLUNTEER".equals(role)) {
                role = "CIVILIAN";
            }
            String key = nric + ":" + role;
            UserProfile user = store.users.get(key);
            if (user == null) {
                user = new UserProfile();
                user.nric = nric;
                user.role = role;
                user.name = "VOLUNTEER".equals(role) ? "Volunteer Responder" : "Civilian User";
                store.users.put(key, user);
                store.saveUsers();
            }
            String dashTitle = "VOLUNTEER".equals(role) ? "Volunteer Hub" : "Civilian Hub";
            String json = "{\"ok\":true,\"user\":" + userToJson(user, dashTitle) + "}";
            sendJson(ex, 200, json);
        } catch (ValidationException ve) {
            sendJson(ex, 400, "{\"ok\":false,\"error\":" + jsonStr(ve.getMessage()) + "}");
        } catch (Exception e) {
            sendJson(ex, 500, "{\"ok\":false,\"error\":\"Login error\"}");
        }
    }

    private static void handleProfile(HttpExchange ex) throws IOException {
        if (handleCorsPreflight(ex)) return;
        if (!"POST".equalsIgnoreCase(ex.getRequestMethod())) {
            sendJson(ex, 405, "{\"ok\":false,\"error\":\"Method not allowed\"}");
            return;
        }
        try {
            String body = readBody(ex);
            String nric = extractJsonString(body, "nric").trim();
            String role = extractJsonString(body, "role").trim().toUpperCase();
            if (!isValidNric(nric)) {
                throw new ValidationException("Valid NRIC is required.");
            }
            String key = nric + ":" + role;
            UserProfile u = store.users.computeIfAbsent(key, k -> {
                UserProfile np = new UserProfile();
                np.nric = nric;
                np.role = role;
                return np;
            });
            u.name = extractJsonString(body, "name").trim();
            u.address = extractJsonString(body, "address").trim();
            u.emergencyContact = extractJsonString(body, "emergencyContact").trim();
            u.familyCount = extractJsonInt(body, "familyCount", 0);
            u.familyDetails = extractJsonString(body, "familyDetails").trim();
            u.bloodType = defaultIfBlank(extractJsonString(body, "bloodType").trim(), "Unknown");
            u.allergies = defaultIfBlank(extractJsonString(body, "allergies").trim(), "None");
            u.okuStatus = extractJsonBool(body, "okuStatus");
            u.okuRegistration = extractJsonString(body, "okuRegistration").trim();
            u.medicationIntake = defaultIfBlank(extractJsonString(body, "medicationIntake").trim(), "None");
            u.medicationSchedule = extractJsonString(body, "medicationSchedule").trim();
            u.lat = extractJsonDouble(body, "lat", u.lat);
            u.lng = extractJsonDouble(body, "lng", u.lng);
            u.termsAccepted = extractJsonBool(body, "termsAccepted");

            if (!u.termsAccepted) {
                throw new ValidationException("Terms and Conditions must be accepted before saving profile.");
            }
            store.saveUsers();
            String dashTitle = "VOLUNTEER".equals(role) ? "Volunteer Hub" : "Civilian Hub";
            sendJson(ex, 200, "{\"ok\":true,\"user\":" + userToJson(u, dashTitle) + "}");
        } catch (ValidationException ve) {
            sendJson(ex, 400, "{\"ok\":false,\"error\":" + jsonStr(ve.getMessage()) + "}");
        }
    }

    private static void handleRoutes(HttpExchange ex) throws IOException {
        if (handleCorsPreflight(ex)) return;
        Map<String, String> q = parseQuery(ex.getRequestURI().getRawQuery());
        double lat = parseDouble(q.get("lat"), 3.1390);
        double lng = parseDouble(q.get("lng"), 101.6869);

        List<String> items = new ArrayList<>();
        for (RouteHazard r : store.routes) {
            double dist = GeoService.haversineKm(lat, lng, r.lat, r.lng);
            boolean within5Km = dist <= 5.0;
            items.add("{"
                    + "\"id\":" + jsonStr(r.id) + ","
                    + "\"roadName\":" + jsonStr(r.roadName) + ","
                    + "\"lat\":" + r.lat + ","
                    + "\"lng\":" + r.lng + ","
                    + "\"hazardType\":" + jsonStr(r.hazardType) + ","
                    + "\"status\":" + jsonStr(r.status) + ","
                    + "\"notes\":" + jsonStr(r.notes) + ","
                    + "\"distanceKm\":" + dist + ","
                    + "\"within5Km\":" + within5Km
                    + "}");
        }
        sendJson(ex, 200, "{\"ok\":true,\"routes\":[" + String.join(",", items) + "]}");
    }

    private static void handleRouteStatus(HttpExchange ex) throws IOException {
        if (handleCorsPreflight(ex)) return;
        String body = readBody(ex);
        String id = extractJsonString(body, "id").trim();
        String status = extractJsonString(body, "status").trim().toUpperCase();
        if (!List.of("OBSTRUCTED", "CLEARING", "CLEARED").contains(status)) {
            sendJson(ex, 400, "{\"ok\":false,\"error\":\"Invalid status\"}");
            return;
        }
        for (RouteHazard r : store.routes) {
            if (r.id.equals(id)) {
                r.status = status;
                store.saveRoutes();
                sendJson(ex, 200, "{\"ok\":true}");
                return;
            }
        }
        sendJson(ex, 404, "{\"ok\":false,\"error\":\"Route not found\"}");
    }

    private static void handlePps(HttpExchange ex) throws IOException {
        if (handleCorsPreflight(ex)) return;
        Map<String, String> q = parseQuery(ex.getRequestURI().getRawQuery());
        double lat = parseDouble(q.get("lat"), 3.1390);
        double lng = parseDouble(q.get("lng"), 101.6869);

        class PpsRow {
            PpsShelter p;
            double dist;
            boolean hazard;
            String hazardSummary;
        }
        List<PpsRow> rows = new ArrayList<>();
        for (PpsShelter p : store.ppsShelters) {
            double dist = GeoService.haversineKm(lat, lng, p.lat, p.lng);
            if (dist <= 20.0) {
                PpsRow row = new PpsRow();
                row.p = p;
                row.dist = dist;
                row.hazard = false;
                row.hazardSummary = "";
                for (RouteHazard r : store.routes) {
                    if (!"CLEARED".equals(r.status)) {
                        double segDist = GeoService.pointToSegmentKm(r.lat, r.lng, lat, lng, p.lat, p.lng);
                        if (segDist <= 2.0) {
                            row.hazard = true;
                            row.hazardSummary = r.roadName + " (" + r.hazardType + ", " + r.status + ")";
                            break;
                        }
                    }
                }
                rows.add(row);
            }
        }
        rows.sort(Comparator.comparingDouble(a -> a.dist));

        List<String> jsonRows = new ArrayList<>();
        for (PpsRow row : rows) {
            jsonRows.add("{"
                    + "\"id\":" + jsonStr(row.p.id) + ","
                    + "\"name\":" + jsonStr(row.p.name) + ","
                    + "\"lat\":" + row.p.lat + ","
                    + "\"lng\":" + row.p.lng + ","
                    + "\"maxCapacity\":" + row.p.maxCapacity + ","
                    + "\"pastYears\":" + jsonStr(row.p.pastYears) + ","
                    + "\"picPhone\":" + jsonStr(row.p.picPhone) + ","
                    + "\"distanceKm\":" + row.dist + ","
                    + "\"pathHazard\":" + row.hazard + ","
                    + "\"hazardSummary\":" + jsonStr(row.hazardSummary)
                    + "}");
        }
        sendJson(ex, 200, "{\"ok\":true,\"ppsList\":[" + String.join(",", jsonRows) + "]}");
    }

    private static void handleAmber(HttpExchange ex) throws IOException {
        if (handleCorsPreflight(ex)) return;
        if ("POST".equalsIgnoreCase(ex.getRequestMethod())) {
            String body = readBody(ex);
            String nric = extractJsonString(body, "nric").trim();
            String cat = extractJsonString(body, "riskCategory").trim();
            String needs = extractJsonString(body, "needs").trim();
            double lat = extractJsonDouble(body, "lat", 3.1390);
            double lng = extractJsonDouble(body, "lng", 101.6869);
            if (nric.isEmpty() || needs.isEmpty()) {
                sendJson(ex, 400, "{\"ok\":false,\"error\":\"NRIC and needs are required.\"}");
                return;
            }
            AmberAlert alert = new AmberAlert("AMB-" + (store.amberAlerts.size() + 1), nric, cat, needs, lat, lng);
            store.amberAlerts.add(alert);
            store.saveAmber();
        }

        Map<String, String> q = parseQuery(ex.getRequestURI().getRawQuery());
        double lat = parseDouble(q.get("lat"), 3.1390);
        double lng = parseDouble(q.get("lng"), 101.6869);

        List<String> list = new ArrayList<>();
        for (AmberAlert a : store.amberAlerts) {
            double dist = GeoService.haversineKm(lat, lng, a.lat, a.lng);
            boolean within2Km = dist <= 2.0;
            list.add("{"
                    + "\"id\":" + jsonStr(a.id) + ","
                    + "\"nric\":" + jsonStr(a.nric) + ","
                    + "\"riskCategory\":" + jsonStr(a.riskCategory) + ","
                    + "\"needs\":" + jsonStr(a.needs) + ","
                    + "\"distanceKm\":" + dist + ","
                    + "\"within2Km\":" + within2Km
                    + "}");
        }
        sendJson(ex, 200, "{\"ok\":true,\"alerts\":[" + String.join(",", list) + "]}");
    }

    private static void handleTickets(HttpExchange ex) throws IOException {
        if (handleCorsPreflight(ex)) return;
        if ("POST".equalsIgnoreCase(ex.getRequestMethod())) {
            String body = readBody(ex);
            String nric = extractJsonString(body, "nric").trim();
            String name = defaultIfBlank(extractJsonString(body, "name").trim(), "Resident");
            String cat = extractJsonString(body, "category").trim();
            String locText = extractJsonString(body, "locationText").trim();
            double lat = extractJsonDouble(body, "lat", 3.1390);
            double lng = extractJsonDouble(body, "lng", 101.6869);
            int volNeeded = Math.max(1, extractJsonInt(body, "volunteersNeeded", 1));
            long nowMin = System.currentTimeMillis() / 60000L;

            HelpTicket t = new HelpTicket(
                    "TKT-" + (100 + store.tickets.size() + 1),
                    nric, name, cat, locText, lat, lng, volNeeded, nowMin, "OPEN"
            );
            store.tickets.add(t);
            store.saveTickets();
        }

        Map<String, String> q = parseQuery(ex.getRequestURI().getRawQuery());
        double lat = parseDouble(q.get("lat"), 3.1390);
        double lng = parseDouble(q.get("lng"), 101.6869);
        long nowMin = System.currentTimeMillis() / 60000L;

        List<HelpTicket> sorted = new ArrayList<>(store.tickets);
        sorted.sort(Comparator.comparingLong(t -> t.createdEpochMinutes));

        List<String> rows = new ArrayList<>();
        for (HelpTicket t : sorted) {
            long waitMins = Math.max(1L, nowMin - t.createdEpochMinutes);
            double dist = GeoService.haversineKm(lat, lng, t.lat, t.lng);
            rows.add("{"
                    + "\"id\":" + jsonStr(t.id) + ","
                    + "\"requesterName\":" + jsonStr(t.requesterName) + ","
                    + "\"category\":" + jsonStr(t.category) + ","
                    + "\"locationText\":" + jsonStr(t.locationText) + ","
                    + "\"distanceKm\":" + dist + ","
                    + "\"volunteersNeeded\":" + t.volunteersNeeded + ","
                    + "\"minutesWaiting\":" + waitMins + ","
                    + "\"status\":" + jsonStr(t.status)
                    + "}");
        }
        sendJson(ex, 200, "{\"ok\":true,\"tickets\":[" + String.join(",", rows) + "]}");
    }

    private static void handleTicketRespond(HttpExchange ex) throws IOException {
        if (handleCorsPreflight(ex)) return;
        String body = readBody(ex);
        String id = extractJsonString(body, "id").trim();
        String action = extractJsonString(body, "action").trim().toUpperCase();
        for (HelpTicket t : store.tickets) {
            if (t.id.equals(id)) {
                t.status = "ACCEPT".equals(action) ? "ACCEPTED" : "DECLINED";
                store.saveTickets();
                sendJson(ex, 200, "{\"ok\":true,\"status\":" + jsonStr(t.status) + "}");
                return;
            }
        }
        sendJson(ex, 404, "{\"ok\":false,\"error\":\"Ticket not found\"}");
    }

    private static void handleLostFound(HttpExchange ex) throws IOException {
        if (handleCorsPreflight(ex)) return;
        String body = readBody(ex);
        String item = extractJsonString(body, "itemName").trim();
        double lat = extractJsonDouble(body, "lat", 3.1390);
        double lng = extractJsonDouble(body, "lng", 101.6869);
        if (item.isEmpty()) {
            sendJson(ex, 400, "{\"ok\":false,\"error\":\"Please enter an item name.\"}");
            return;
        }
        PpsShelter nearest = store.ppsShelters.get(0);
        double best = Double.MAX_VALUE;
        for (PpsShelter p : store.ppsShelters) {
            double d = GeoService.haversineKm(lat, lng, p.lat, p.lng);
            if (d < best) {
                best = d;
                nearest = p;
            }
        }
        sendJson(ex, 200, "{\"ok\":true,\"itemName\":" + jsonStr(item) + ",\"collectionPps\":" + jsonStr(nearest.name + " (" + best + " km)") + "}");
    }

    private static void handleStartAi(HttpExchange ex) throws IOException {
        if (handleCorsPreflight(ex)) return;
        String body = readBody(ex);
        String msg = extractJsonString(body, "message");
        String role = extractJsonString(body, "role");
        double lat = extractJsonDouble(body, "lat", 3.1390);
        double lng = extractJsonDouble(body, "lng", 101.6869);
        String reply = startAi.reply(msg, role, lat, lng, store);
        sendJson(ex, 200, "{\"ok\":true,\"reply\":" + jsonStr(reply) + "}");
    }

    private static String userToJson(UserProfile u, String dashTitle) {
        return "{"
                + "\"nric\":" + jsonStr(u.nric) + ","
                + "\"role\":" + jsonStr(u.role) + ","
                + "\"dashboardTitle\":" + jsonStr(dashTitle) + ","
                + "\"name\":" + jsonStr(u.name) + ","
                + "\"address\":" + jsonStr(u.address) + ","
                + "\"emergencyContact\":" + jsonStr(u.emergencyContact) + ","
                + "\"familyCount\":" + u.familyCount + ","
                + "\"familyDetails\":" + jsonStr(u.familyDetails) + ","
                + "\"bloodType\":" + jsonStr(u.bloodType) + ","
                + "\"allergies\":" + jsonStr(u.allergies) + ","
                + "\"okuStatus\":" + u.okuStatus + ","
                + "\"okuRegistration\":" + jsonStr(u.okuRegistration) + ","
                + "\"medicationIntake\":" + jsonStr(u.medicationIntake) + ","
                + "\"medicationSchedule\":" + jsonStr(u.medicationSchedule) + ","
                + "\"termsAccepted\":" + u.termsAccepted
                + "}";
    }

    private static boolean isValidNric(String nric) {
        return nric.matches("\\d{6}-\\d{2}-\\d{4}") || nric.matches("\\d{12}");
    }

    private static boolean handleCorsPreflight(HttpExchange ex) throws IOException {
        Headers h = ex.getResponseHeaders();
        h.set("Access-Control-Allow-Origin", "*");
        h.set("Access-Control-Allow-Methods", "GET, POST, OPTIONS");
        h.set("Access-Control-Allow-Headers", "Content-Type");
        if ("OPTIONS".equalsIgnoreCase(ex.getRequestMethod())) {
            ex.sendResponseHeaders(204, -1);
            return true;
        }
        return false;
    }

    private static void sendJson(HttpExchange ex, int status, String json) throws IOException {
        Headers h = ex.getResponseHeaders();
        h.set("Content-Type", "application/json; charset=UTF-8");
        h.set("Access-Control-Allow-Origin", "*");
        byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
        ex.sendResponseHeaders(status, bytes.length);
        try (OutputStream os = ex.getResponseBody()) {
            os.write(bytes);
        }
    }

    private static String readBody(HttpExchange ex) throws IOException {
        try (InputStream is = ex.getRequestBody()) {
            return new String(is.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    private static Map<String, String> parseQuery(String raw) {
        Map<String, String> map = new HashMap<>();
        if (raw == null || raw.isEmpty()) return map;
        for (String pair : raw.split("&")) {
            String[] kv = pair.split("=", 2);
            if (kv.length == 2) {
                map.put(URLDecoder.decode(kv[0], StandardCharsets.UTF_8),
                        URLDecoder.decode(kv[1], StandardCharsets.UTF_8));
            }
        }
        return map;
    }

    private static String extractJsonString(String json, String key) {
        Matcher m = Pattern.compile("\"" + Pattern.quote(key) + "\"\\s*:\\s*\"((?:\\\\.|[^\"\\\\])*)\"").matcher(json);
        if (m.find()) {
            return m.group(1).replace("\\\"", "\"").replace("\\\\", "\\");
        }
        return "";
    }

    private static int extractJsonInt(String json, String key, int def) {
        Matcher m = Pattern.compile("\"" + Pattern.quote(key) + "\"\\s*:\\s*(-?\\d+)").matcher(json);
        if (m.find()) {
            try { return Integer.parseInt(m.group(1)); } catch (Exception ignored) {}
        }
        String s = extractJsonString(json, key);
        try { return Integer.parseInt(s.trim()); } catch (Exception ignored) {}
        return def;
    }

    private static double extractJsonDouble(String json, String key, double def) {
        Matcher m = Pattern.compile("\"" + Pattern.quote(key) + "\"\\s*:\\s*(-?\\d+(?:\\.\\d+)?)").matcher(json);
        if (m.find()) {
            try { return Double.parseDouble(m.group(1)); } catch (Exception ignored) {}
        }
        return def;
    }

    private static boolean extractJsonBool(String json, String key) {
        Matcher m = Pattern.compile("\"" + Pattern.quote(key) + "\"\\s*:\\s*(true|false)", Pattern.CASE_INSENSITIVE).matcher(json);
        return m.find() && Boolean.parseBoolean(m.group(1));
    }

    private static String jsonStr(String s) {
        if (s == null) return "\"\"";
        return "\"" + s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n") + "\"";
    }

    private static String defaultIfBlank(String s, String def) {
        return (s == null || s.isBlank()) ? def : s;
    }

    private static double parseDouble(String s, double def) {
        if (s == null) return def;
        try { return Double.parseDouble(s.trim()); } catch (Exception e) { return def; }
    }
}