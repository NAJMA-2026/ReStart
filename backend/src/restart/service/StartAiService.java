package restart.service;

import restart.model.HelpTicket;
import restart.model.PpsShelter;
import restart.model.RouteHazard;

import java.util.List;

public class StartAiService {

    public String reply(String message, String role, double lat, double lng, DataStore store) {
        String q = (message == null ? "" : message).toLowerCase().trim();

        if (q.contains("ticket") || q.contains("help") || q.contains("volunteer") || q.contains("water") || q.contains("food")) {
            long openCount = store.tickets.stream().filter(t -> "OPEN".equals(t.status)).count();
            if ("VOLUNTEER".equalsIgnoreCase(role)) {
                return "There are currently " + openCount + " OPEN help tickets sorted by longest waiting time. Open HelpOthers to accept or decline requests.";
            }
            return "You can submit a HelpNow request with your name, GPS location, and volunteers needed. There are currently " + openCount + " open tickets in the queue.";
        }

        if (q.contains("pps") || q.contains("shelter") || q.contains("evacuat")) {
            PpsShelter nearest = null;
            double bestDist = Double.MAX_VALUE;
            for (PpsShelter p : store.ppsShelters) {
                double d = GeoService.haversineKm(lat, lng, p.lat, p.lng);
                if (d < bestDist) {
                    bestDist = d;
                    nearest = p;
                }
            }
            if (nearest != null) {
                return "Nearest PPS shelter is " + nearest.name + " (" + bestDist + " km away, capacity " + nearest.maxCapacity + ", PIC: " + nearest.picPhone + "). Check PPS Near Me for route hazard warnings.";
            }
            return "Open PPS Near Me to view nearby relief centers within 20 km.";
        }

        if (q.contains("route") || q.contains("road") || q.contains("flood") || q.contains("hazard")) {
            long obstructed = store.routes.stream().filter(r -> !"CLEARED".equals(r.status)).count();
            return "There are currently " + obstructed + " active/non-cleared route hazards reported. Open Routes to view the live map and status controls.";
        }

        if (q.contains("amber") || q.contains("elderly") || q.contains("infant") || q.contains("oku")) {
            return "Amber Alert highlights high-risk individuals (elderly alone, single mothers with infants, OKU, bedridden patients) within 2.0 km. Open Amber Alert to view or register cases.";
        }

        if (q.contains("prep") || q.contains("checklist") || q.contains("pack")) {
            return "Open Preparation Checklist to track essential items like water, food, first aid kit, flashlights, powerbanks, and documents.";
        }

        if (q.contains("safety") || q.contains("after") || q.contains("gas") || q.contains("crack")) {
            return "Open Safety Checklist to inspect walls, electricity, gas smell, molds, and harmful animals before re-entering premises.";
        }

        if (q.contains("lost") || q.contains("found") || q.contains("mykad") || q.contains("wallet")) {
            return "Open Lost and Found to check or register missing items and see which PPS shelter holds found items.";
        }

        if (q.contains("health") || q.contains("med") || q.contains("blood") || q.contains("allerg")) {
            return "Open Health to review your blood type, allergies, medication intake schedule, and basic first-aid reminders.";
        }

        if (q.contains("profile") || q.contains("nric") || q.contains("family")) {
            return "Open Profile to update your NRIC details, family members, OKU status, and medical information.";
        }

        return "I'm StartAI for ReStart. Ask me about PPS shelters, Routes & road hazards, HelpNow / HelpOthers tickets, Amber Alert, Preparation/Safety Checklists, Lost and Found, Health, or Profile.";
    }
}