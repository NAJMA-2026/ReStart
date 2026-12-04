const API_BASE = "[https://restart-ocvn.onrender.com/api](https://restart-ocvn.onrender.com/api)";
const GPS_CACHE_KEY = "restart_last_gps";

let state = {
  user: null,
  lat: 3.1390,
  lng: 101.6869,
  gpsMode: "Default",
  gpsTime: "",
  activeTab: "PROFILE",
  pendingProfilePayload: null,
  checklist: [
    "Personal documents",
    "Natural disasters insurance",
    "First aid kit",
    "Medications (over the counter medications)",
    "Flashlights",
    "Bottled water (minimum 3-days supply)",
    "Ready-to-eat food",
    "Walkie talkies",
    "Radios",
    "Powerbanks and batteries",
    "Whistle",
    "Clothes"
  ],
  checkedItems: {},
  contacts: [
    { name: "Emergency Hotline MERS 999", age: "-", relation: "Emergency", phone: "999" }
  ],
  safetyChecks: [
    "Cracks in walls",
    "Harmful animals",
    "Electricity",
    "Gas smell",
    "Molds"
  ],
  safetyChecked: {}
};

const CIVILIAN_TILES = [
  { id: "PROFILE", icon: "👤", label: "Profile" },
  { id: "CHECKLIST", icon: "☑️", label: "Preparation Checklist" },
  { id: "CONTACTS", icon: "📞", label: "Emergency Contact" },
  { id: "ROUTES", icon: "🛣️", label: "Routes" },
  { id: "PPS", icon: "🏠", label: "PPS Near Me" },
  { id: "AMBER", icon: "🚨", label: "Amber Alert" },
  { id: "HELP_NOW", icon: "🤝", label: "HelpNow" },
  { id: "SAFETY", icon: "🏡", label: "Safety Checklist" },
  { id: "LOST_FOUND", icon: "🤔", label: "Lost and Found" },
  { id: "HEALTH", icon: "🩺", label: "Health" }
];

const VOLUNTEER_TILES = [
  { id: "PROFILE", icon: "👤", label: "Profile" },
  { id: "ROUTES", icon: "🛣️", label: "Routes" },
  { id: "HELP_OTHERS", icon: "🤝", label: "HelpOthers" }
];

const DISASTER_NEWS = [
  {
    title: "Monsoon Flood Advisory — East Coast",
    desc: "Heavy rain alerts issued; monitor low-lying roads and PPS updates.",
    img: "https://images.unsplash.com/photo-1547683905-f686c993aae5?auto=format&fit=crop&w=500&q=60"
  },
  {
    title: "Community Relief Supply Hubs Open",
    desc: "Volunteers coordinating clean water, blankets, and medical kits.",
    img: "https://images.unsplash.com/photo-1593113598332-cd288d649433?auto=format&fit=crop&w=500&q=60"
  },
  {
    title: "Global Seismic & Weather Watch",
    desc: "Regional agencies share early warnings and safe shelter guidance.",
    img: "https://images.unsplash.com/photo-1469571486292-0ba58a3f068b?auto=format&fit=crop&w=500&q=60"
  }
];

async function checkBackend() {
  const pill = document.getElementById("backend-status");
  try {
    const res = await fetch(`${API_BASE}/routes?lat=3.139&lng=101.6869`);
    if (res.ok) {
      pill.textContent = "Java Backend Connected";
      pill.style.background = "#2e7d32";
    } else {
      pill.textContent = "Backend Error";
    }
  } catch {
    pill.textContent = "Start Java Server (:8080)";
    pill.style.background = "#c62828";
  }
}

function loadCachedGps() {
  const raw = localStorage.getItem(GPS_CACHE_KEY);
  if (raw) {
    try {
      const c = JSON.parse(raw);
      state.lat = c.lat;
      state.lng = c.lng;
      state.gpsMode = "Cached / Last Known";
      state.gpsTime = c.timestamp;
      updateGpsBadge();
    } catch {}
  }
}

function requestLiveGps() {
  if (!navigator.geolocation) {
    state.gpsMode = "Unavailable (Use Manual GPS)";
    updateGpsBadge();
    return;
  }
  navigator.geolocation.getCurrentPosition(
    (pos) => {
      state.lat = Number(pos.coords.latitude.toFixed(4));
      state.lng = Number(pos.coords.longitude.toFixed(4));
      state.gpsMode = "Live GPS";
      state.gpsTime = new Date().toLocaleTimeString();
      localStorage.setItem(GPS_CACHE_KEY, JSON.stringify({
        lat: state.lat,
        lng: state.lng,
        timestamp: state.gpsTime
      }));
      updateGpsBadge();
      refreshProximityAlerts();
      renderActiveFeature();
    },
    () => {
      loadCachedGps();
      if (state.gpsMode !== "Cached / Last Known") {
        state.gpsMode = "GPS Denied (Cached/Manual)";
      }
      updateGpsBadge();
    },
    { enableHighAccuracy: false, timeout: 6000, maximumAge: 60000 }
  );
}

function updateGpsBadge() {
  const badge = document.getElementById("gps-badge");
  const timePart = state.gpsTime ? ` (${state.gpsTime})` : "";
  badge.textContent = `GPS: ${state.lat}, ${state.lng} • ${state.gpsMode}${timePart}`;
}

async function login(role) {
  const nric = document.getElementById("nric-input").value.trim();
  const errEl = document.getElementById("login-error");
  errEl.textContent = "";
  try {
    const res = await fetch(`${API_BASE}/login`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ nric, role })
    });
    const data = await res.json();
    if (!data.ok) {
      errEl.textContent = data.error || "Login failed.";
      return;
    }
    state.user = data.user;
    state.activeTab = "PROFILE";
    document.getElementById("login-view").classList.add("hidden");
    document.getElementById("app-view").classList.remove("hidden");
    document.getElementById("dash-title").textContent = `${data.user.dashboardTitle} — ReStart`;
    document.getElementById("header-nric").textContent = data.user.nric;
    document.getElementById("incoming-job-card").classList.toggle("hidden", data.user.role !== "VOLUNTEER");

    renderTiles();
    requestLiveGps();
    refreshProximityAlerts();
    renderActiveFeature();
  } catch (e) {
    errEl.textContent = "Cannot reach Java backend at http://localhost:8080.";
  }
}

function renderTiles() {
  const grid = document.getElementById("feature-grid");
  const tiles = state.user.role === "VOLUNTEER" ? VOLUNTEER_TILES : CIVILIAN_TILES;
  grid.innerHTML = tiles.map(t => `
    <button class="feature-tile ${state.activeTab === t.id ? "active" : ""}" onclick="selectTab('${t.id}')">
      <span class="feature-emoji">${t.icon}</span>
      <strong>${t.label}</strong>
    </button>
  `).join("");
}

function selectTab(tabId) {
  state.activeTab = tabId;
  renderTiles();
  renderActiveFeature();
}

async function refreshProximityAlerts() {
  const banner = document.getElementById("amber-banner");
  try {
    const res = await fetch(`${API_BASE}/amber?lat=${state.lat}&lng=${state.lng}`);
    const data = await res.json();
    if (data.ok && Array.isArray(data.alerts)) {
      const near = data.alerts.filter(a => a.within2Km);
      if (near.length > 0) {
        const first = near[0];
        banner.textContent = `🚨 AMBER ALERT (${first.distanceKm} km away): ${first.riskCategory} — Needs: ${first.needs}`;
        banner.classList.remove("hidden");
      } else {
        banner.classList.add("hidden");
      }
    }
  } catch {}
}

async function renderActiveFeature() {
  const panel = document.getElementById("feature-panel");
  const tab = state.activeTab;

  if (tab === "PROFILE") {
    const u = state.user;
    panel.innerHTML = `
      <h3>Profile (${u.role})</h3>
      <label>Full Name</label>
      <input id="p-name" value="${esc(u.name)}" />
      <label>NRIC</label>
      <input id="p-nric" value="${esc(u.nric)}" disabled />
      <label>Address</label>
      <input id="p-address" value="${esc(u.address)}" />
      <label>Emergency Contact</label>
      <input id="p-emer" value="${esc(u.emergencyContact)}" />
      <label>Number of Family Members</label>
      <input id="p-fam-count" type="number" min="0" value="${u.familyCount}" />
      <label>Family Members (Name | Age | Contact, separated by semicolon)</label>
      <input id="p-fam-details" placeholder="Ali | 12 | 0123456789; Mei | 40 | 0198765432" value="${esc(u.familyDetails)}" />
      <label>Blood Type</label>
      <input id="p-blood" value="${esc(u.bloodType)}" />
      <label>Allergies</label>
      <input id="p-allergies" value="${esc(u.allergies)}" />
      <label><input id="p-oku" type="checkbox" ${u.okuStatus ? "checked" : ""} /> OKU Status</label>
      <input id="p-oku-reg" placeholder="OKU Registration No. (if any)" value="${esc(u.okuRegistration)}" />
      <label>Medication Intake</label>
      <input id="p-med" value="${esc(u.medicationIntake)}" />
      <label>Medication Intake Schedule (if any)</label>
      <input id="p-med-sched" value="${esc(u.medicationSchedule)}" />
      <button class="btn-primary" onclick="openTermsPopup()">Save Profile</button>
    `;
    return;
  }

  if (tab === "CHECKLIST") {
    const done = state.checklist.filter(item => state.checkedItems[item]).length;
    const pct = Math.round((done / state.checklist.length) * 100);
    panel.innerHTML = `
      <h3>Preparation Checklist — ${pct}% Ready</h3>
      <div class="progress-wrap"><div class="progress-fill" style="width:${pct}%"></div></div>
      ${state.checklist.map(item => `
        <label style="display:block;margin-bottom:8px;">
          <input type="checkbox" ${state.checkedItems[item] ? "checked" : ""} onchange="togglePrep('${esc(item)}')" />
          ${esc(item)}
        </label>
      `).join("")}
    `;
    return;
  }

  if (tab === "CONTACTS") {
    panel.innerHTML = `
      <h3>Emergency Contacts</h3>
      ${state.contacts.map(c => `
        <div class="note-box">
          <strong>${esc(c.name)}</strong> (${esc(c.relation)}, Age: ${esc(c.age)}) — ${esc(c.phone)}
        </div>
      `).join("")}
      <h4>➕ Add Contact</h4>
      <input id="c-name" placeholder="Name" />
      <input id="c-age" placeholder="Age" />
      <input id="c-rel" placeholder="Relation" />
      <input id="c-phone" placeholder="Phone Number" />
      <button class="btn-primary" onclick="addContact()">Add to Emergency List</button>
    `;
    return;
  }

  if (tab === "ROUTES") {
    const res = await fetch(`${API_BASE}/routes?lat=${state.lat}&lng=${state.lng}`);
    const data = await res.json();
    const routes = data.routes || [];
    const near5 = routes.filter(r => r.within5Km && r.status !== "CLEARED");

    panel.innerHTML = `
      <h3>Routes & Road Hazards</h3>
      ${near5.length ? `<div class="note-box status-OBSTRUCTED">⚠️ Warning: ${near5.length} obstructed route(s) within 5 km of your GPS!</div>` : ""}
      <div id="leaflet-map" class="map-box"></div>
      ${routes.map(r => `
        <div class="note-box status-${r.status}">
          <strong>${esc(r.roadName)}</strong> (${r.distanceKm} km) — <b>${r.hazardType}</b> [${r.status}]
          <p style="margin:6px 0;">${esc(r.notes)}</p>
          <label>Responder / Volunteer Status Control:</label>
          <select onchange="updateRouteStatus('${r.id}', this.value)">
            <option value="OBSTRUCTED" ${r.status === "OBSTRUCTED" ? "selected" : ""}>Obstructed (Red)</option>
            <option value="CLEARING" ${r.status === "CLEARING" ? "selected" : ""}>Clearing Process (Yellow)</option>
            <option value="CLEARED" ${r.status === "CLEARED" ? "selected" : ""}>Cleared (Green)</option>
          </select>
        </div>
      `).join("")}
    `;
    drawRoutesMap(routes);
    return;
  }

  if (tab === "PPS") {
    const res = await fetch(`${API_BASE}/pps?lat=${state.lat}&lng=${state.lng}`);
    const data = await res.json();
    const list = data.ppsList || [];
    panel.innerHTML = `
      <h3>PPS Near Me (Within 20 km, Nearest First)</h3>
      <select id="pps-select" onchange="showPpsDetail()">
        <option value="">-- Select a PPS Shelter --</option>
        ${list.map((p, idx) => `<option value="${idx}">${esc(p.name)} (${p.distanceKm} km)</option>`).join("")}
      </select>
      <div id="pps-detail" class="note-box">Select a PPS shelter above or on the map.</div>
      <div id="leaflet-map" class="map-box"></div>
    `;
    window._ppsList = list;
    drawPpsMap(list);
    return;
  }

  if (tab === "AMBER") {
    const res = await fetch(`${API_BASE}/amber?lat=${state.lat}&lng=${state.lng}`);
    const data = await res.json();
    const alerts = data.alerts || [];
    panel.innerHTML = `
      <h3>Amber Alert — High-Risk Victims (2.0 km Radius)</h3>
      ${alerts.map(a => `
        <div class="note-box ${a.within2Km ? "status-OBSTRUCTED" : ""}">
          <strong>${esc(a.riskCategory)}</strong> (${a.distanceKm} km away) — NRIC: ${esc(a.nric)}<br/>
          Needs: ${esc(a.needs)} ${a.within2Km ? "<b>[WITHIN 2.0 KM]</b>" : ""}
        </div>
      `).join("")}
      <h4>Register High-Risk Individual</h4>
      <input id="a-nric" placeholder="NRIC" />
      <select id="a-cat">
        <option>Elderly living alone</option>
        <option>Single mother with infant</option>
        <option>OKU individual</option>
        <option>Bedridden patient</option>
      </select>
      <input id="a-needs" placeholder="Urgent assistance needed" />
      <button class="btn-primary" onclick="registerAmber()">Save Amber Alert</button>
    `;
    return;
  }

  if (tab === "HELP_NOW" || tab === "HELP_OTHERS") {
    const res = await fetch(`${API_BASE}/tickets?lat=${state.lat}&lng=${state.lng}`);
    const data = await res.json();
    const tickets = data.tickets || [];
    const options = [
      "Send water and food to my residence",
      "Send medication to my residence",
      "Urgent evacuation involving elderly and children",
      "4WD vehicle needed",
      "Power outage at my residence"
    ];

    panel.innerHTML = `
      <h3>${tab === "HELP_OTHERS" ? "HelpOthers — Volunteer Queue" : "HelpNow & Volunteer Now"}</h3>
      <div class="note-box">
        <h4>Submit Help Ticket (Always Visible)</h4>
        <label>Quick Option</label>
        <select id="t-cat">
          ${options.map(o => `<option value="${esc(o)}">${esc(o)}</option>`).join("")}
        </select>
        <label>1. Name</label>
        <input id="t-name" value="${esc(state.user.name || state.user.nric)}" />
        <label>2. Location (GPS)</label>
        <input id="t-loc" value="${state.lat}, ${state.lng}" />
        <label>3. Number of Volunteers Needed</label>
        <input id="t-vol" type="number" min="1" value="2" />
        <button class="btn-primary" onclick="submitTicket()">Submit Help Ticket</button>
      </div>
      <h4>Tickets Sorted by Urgency (Longest Waiting First)</h4>
      ${tickets.map(t => `
        <div class="note-box">
          <strong>[${esc(t.id)}] ${esc(t.category)}</strong> — <em>${t.status}</em><br/>
          Requester: ${esc(t.requesterName)} | Location: ${esc(t.locationText)} (${t.distanceKm} km) | Volunteers: ${t.volunteersNeeded} | Waiting: ${t.minutesWaiting} min
          ${state.user.role === "VOLUNTEER" && t.status === "OPEN" ? `
            <div style="margin-top:8px;display:flex;gap:8px;">
              <button class="btn-sm" onclick="respondTicket('${t.id}', 'ACCEPT')">Accept</button>
              <button class="btn-xs" onclick="respondTicket('${t.id}', 'DECLINE')">Decline</button>
            </div>
          ` : ""}
        </div>
      `).join("")}
    `;
    return;
  }

  if (tab === "SAFETY") {
    panel.innerHTML = `
      <h3>Post-Disaster Safety Checklist</h3>
      ${state.safetyChecks.map(item => `
        <label style="display:block;margin-bottom:8px;">
          <input type="checkbox" ${state.safetyChecked[item] ? "checked" : ""} onchange="toggleSafety('${esc(item)}')" />
          ${esc(item)}
        </label>
      `).join("")}
    `;
    return;
  }

  if (tab === "LOST_FOUND") {
    panel.innerHTML = `
      <h3>Lost and Found</h3>
      <input id="lf-item" placeholder="Lost item (e.g. MyKad & Wallet)" />
      <input id="lf-region" placeholder="Region (e.g. Kuala Lumpur)" />
      <button class="btn-primary" onclick="searchLostFound()">Check / Report Lost Item</button>
      <div id="lf-result" class="note-box" style="margin-top:12px;">Enter an item to check collection PPS.</div>
    `;
    return;
  }

  if (tab === "HEALTH") {
    const u = state.user;
    panel.innerHTML = `
      <h3>Health & Medical Summary</h3>
      <div class="note-box">
        <p><strong>Blood Type:</strong> ${esc(u.bloodType)}</p>
        <p><strong>Allergies:</strong> ${esc(u.allergies)}</p>
        <p><strong>Medication Intake:</strong> ${esc(u.medicationIntake)}</p>
        <p><strong>Schedule:</strong> ${esc(u.medicationSchedule || "Not set")}</p>
        <p><strong>First Aid Tip:</strong> Keep wounds clean, stay hydrated, and contact MERS 999 for medical emergencies.</p>
      </div>
    `;
  }
}

function openTermsPopup() {
  state.pendingProfilePayload = {
    nric: state.user.nric,
    role: state.user.role,
    name: document.getElementById("p-name").value,
    address: document.getElementById("p-address").value,
    emergencyContact: document.getElementById("p-emer").value,
    familyCount: document.getElementById("p-fam-count").value,
    familyDetails: document.getElementById("p-fam-details").value,
    bloodType: document.getElementById("p-blood").value,
    allergies: document.getElementById("p-allergies").value,
    okuStatus: document.getElementById("p-oku").checked,
    okuRegistration: document.getElementById("p-oku-reg").value,
    medicationIntake: document.getElementById("p-med").value,
    medicationSchedule: document.getElementById("p-med-sched").value,
    lat: state.lat,
    lng: state.lng,
    termsAccepted: true
  };
  document.getElementById("terms-modal").classList.remove("hidden");
}

async function saveProfileConfirmed() {
  document.getElementById("terms-modal").classList.add("hidden");
  const res = await fetch(`${API_BASE}/profile`, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify(state.pendingProfilePayload)
  });
  const data = await res.json();
  if (data.ok) {
    state.user = data.user;
    showNotify("Profile saved to Java backend.");
    renderActiveFeature();
  } else {
    showNotify(data.error || "Failed to save profile.");
  }
}

function togglePrep(item) {
  state.checkedItems[item] = !state.checkedItems[item];
  renderActiveFeature();
}

function toggleSafety(item) {
  state.safetyChecked[item] = !state.safetyChecked[item];
}

function addContact() {
  const name = document.getElementById("c-name").value.trim();
  const age = document.getElementById("c-age").value.trim();
  const relation = document.getElementById("c-rel").value.trim();
  const phone = document.getElementById("c-phone").value.trim();
  if (!name || !phone) return;
  state.contacts.push({ name, age: age || "-", relation: relation || "Contact", phone });
  renderActiveFeature();
}

async function updateRouteStatus(id, status) {
  const res = await fetch(`${API_BASE}/routes/status`, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ id, status })
  });
  const data = await res.json();
  if (data.ok) {
    showNotify(`Route ${id} updated to ${status}.`);
    renderActiveFeature();
  }
}

function drawRoutesMap(routes) {
  if (!window.L) return;
  const map = L.map("leaflet-map").setView([state.lat, state.lng], 11);
  L.tileLayer("https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png").addTo(map);
  L.circleMarker([state.lat, state.lng], { radius: 8, color: "#161c19" }).addTo(map).bindPopup("You");
  routes.forEach(r => {
    const color = r.status === "CLEARED" ? "green" : (r.status === "CLEARING" ? "orange" : "red");
    L.circleMarker([r.lat, r.lng], { radius: 9, color }).addTo(map)
      .bindPopup(`<b>${r.roadName}</b><br/>${r.hazardType} (${r.status})`);
  });
}

function drawPpsMap(list) {
  if (!window.L) return;
  const map = L.map("leaflet-map").setView([state.lat, state.lng], 11);
  L.tileLayer("https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png").addTo(map);
  L.circleMarker([state.lat, state.lng], { radius: 8, color: "#161c19" }).addTo(map).bindPopup("Your GPS");
  list.forEach((p, idx) => {
    const icon = L.divIcon({ html: '<div style="font-size:24px;">🏠</div>', className: "" });
    L.marker([p.lat, p.lng], { icon }).addTo(map)
      .on("click", () => {
        document.getElementById("pps-select").value = String(idx);
        showPpsDetail();
      });
  });
}

function showPpsDetail() {
  const idx = document.getElementById("pps-select").value;
  const box = document.getElementById("pps-detail");
  if (idx === "" || !window._ppsList || !window._ppsList[idx]) {
    box.textContent = "Select a PPS shelter above or on the map.";
    return;
  }
  const p = window._ppsList[idx];
  box.innerHTML = `
    <strong>${esc(p.name)}</strong> — ${p.distanceKm} km away<br/>
    Max Capacity: <b>${p.maxCapacity}</b> | Past Years: ${esc(p.pastYears)}<br/>
    Person-in-Charge Contact: <b>${esc(p.picPhone)}</b><br/>
    ${p.pathHazard ? `<span style="color:#c62828;font-weight:700;">⚠️ Route Warning near path: ${esc(p.hazardSummary)}</span>` : `<span style="color:#2e7d32;">✓ No obstructed route within 2 km of direct path.</span>`}
  `;
}

async function registerAmber() {
  const res = await fetch(`${API_BASE}/amber?lat=${state.lat}&lng=${state.lng}`, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({
      nric: document.getElementById("a-nric").value,
      riskCategory: document.getElementById("a-cat").value,
      needs: document.getElementById("a-needs").value,
      lat: state.lat,
      lng: state.lng
    })
  });
  const data = await res.json();
  if (data.ok) {
    refreshProximityAlerts();
    renderActiveFeature();
  }
}

async function submitTicket() {
  const res = await fetch(`${API_BASE}/tickets`, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({
      nric: state.user.nric,
      name: document.getElementById("t-name").value,
      category: document.getElementById("t-cat").value,
      locationText: document.getElementById("t-loc").value,
      lat: state.lat,
      lng: state.lng,
      volunteersNeeded: document.getElementById("t-vol").value
    })
  });
  const data = await res.json();
  if (data.ok) {
    showNotify("New help ticket submitted! Nearby volunteers notified.");
    renderActiveFeature();
  }
}

async function respondTicket(id, action) {
  const res = await fetch(`${API_BASE}/tickets/respond`, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ id, action })
  });
  const data = await res.json();
  if (data.ok) {
    showNotify(`Ticket ${id} marked as ${data.status}.`);
    renderActiveFeature();
  }
}

async function searchLostFound() {
  const res = await fetch(`${API_BASE}/lostfound`, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({
      itemName: document.getElementById("lf-item").value,
      region: document.getElementById("lf-region").value,
      lat: state.lat,
      lng: state.lng
    })
  });
  const data = await res.json();
  const box = document.getElementById("lf-result");
  if (data.ok) {
    box.innerHTML = `Item <strong>${esc(data.itemName)}</strong> registered/matched. Collect at nearest PPS: <strong>${esc(data.collectionPps)}</strong>.`;
  } else {
    box.textContent = data.error;
  }
}

function renderNews() {
  const wrap = document.getElementById("news-scroll");
  wrap.innerHTML = DISASTER_NEWS.map(n => `
    <article class="news-card">
      <img src="${n.img}" alt="${esc(n.title)}" />
      <div class="news-card-body">
        <h4>${esc(n.title)}</h4>
        <p>${esc(n.desc)}</p>
      </div>
    </article>
  `).join("");
}

function showNotify(msg) {
  const strip = document.getElementById("notify-strip");
  strip.textContent = `🔔 ${msg}`;
  strip.classList.remove("hidden");
}

function esc(s) {
  return String(s || "").replace(/[&<>"']/g, m => ({
    "&": "&amp;", "<": "&lt;", ">": "&gt;", "\"": "&quot;", "'": "&#39;"
  }[m]));
}

function addChatBubble(text, who, actionTab = null, actionLabel = "") {
  const box = document.getElementById("startai-messages");
  const div = document.createElement("div");
  div.className = `bubble ${who}`;
  div.textContent = text;
  if (actionTab && who === "ai") {
    const btn = document.createElement("button");
    btn.className = "btn-xs";
    btn.style.display = "block";
    btn.style.marginTop = "8px";
    btn.textContent = actionLabel || "Open Feature";
    btn.onclick = () => {
      if (state.user) selectTab(actionTab);
    };
    div.appendChild(btn);
  }
  box.appendChild(div);
  box.scrollTop = box.scrollHeight;
}

document.getElementById("startai-toggle").onclick = () => {
  document.getElementById("startai-window").classList.toggle("hidden");
};
document.getElementById("startai-close").onclick = () => {
  document.getElementById("startai-window").classList.add("hidden");
};
document.getElementById("startai-new").onclick = () => {
  document.getElementById("startai-messages").innerHTML = "";
  addChatBubble("New session started. How can I help you inside ReStart?", "ai");
};

document.getElementById("startai-form").onsubmit = async (e) => {
  e.preventDefault();
  const input = document.getElementById("startai-input");
  const text = input.value.trim();
  if (!text) return;
  input.value = "";
  addChatBubble(text, "user");

  const typing = document.getElementById("startai-typing");
  typing.classList.remove("hidden");

  try {
    const res = await fetch(`${API_BASE}/startai`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({
        message: text,
        role: state.user ? state.user.role : "CIVILIAN",
        lat: state.lat,
        lng: state.lng
      })
    });
    const data = await res.json();
    typing.classList.add("hidden");
    const reply = data.reply || "Unable to respond right now.";

    let navTab = null;
    let navLabel = "Open Feature";
    const l = reply.toLowerCase();
    if (l.includes("helpnow") || l.includes("ticket")) { navTab = state.user?.role === "VOLUNTEER" ? "HELP_OTHERS" : "HELP_NOW"; navLabel = "Open Tickets"; }
    else if (l.includes("pps")) { navTab = "PPS"; navLabel = "Open PPS Near Me"; }
    else if (l.includes("routes")) { navTab = "ROUTES"; navLabel = "Open Routes"; }
    else if (l.includes("amber")) { navTab = "AMBER"; navLabel = "Open Amber Alert"; }
    else if (l.includes("preparation checklist")) { navTab = "CHECKLIST"; navLabel = "Open Preparation Checklist"; }
    else if (l.includes("safety checklist")) { navTab = "SAFETY"; navLabel = "Open Safety Checklist"; }
    else if (l.includes("lost and found")) { navTab = "LOST_FOUND"; navLabel = "Open Lost and Found"; }
    else if (l.includes("health")) { navTab = "HEALTH"; navLabel = "Open Health"; }
    else if (l.includes("profile")) { navTab = "PROFILE"; navLabel = "Open Profile"; }
    else if (l.includes("emergency contacts")) { navTab = "CONTACTS"; navLabel = "Open Emergency Contacts"; }

    addChatBubble(reply, "ai", navTab, navLabel);
  } catch {
    typing.classList.add("hidden");
    addChatBubble("Network error reaching StartAI on the Java backend. Please ensure ReStartServer is running.", "ai");
  }
};

document.getElementById("btn-login-civilian").onclick = () => login("CIVILIAN");
document.getElementById("btn-login-volunteer").onclick = () => login("VOLUNTEER");
document.getElementById("btn-logout").onclick = () => {
  state.user = null;
  document.getElementById("app-view").classList.add("hidden");
  document.getElementById("login-view").classList.remove("hidden");
};
document.getElementById("btn-profile-top").onclick = () => selectTab("PROFILE");
document.getElementById("btn-refresh-gps").onclick = requestLiveGps;
document.getElementById("btn-apply-gps").onclick = () => {
  const lat = parseFloat(document.getElementById("manual-lat").value);
  const lng = parseFloat(document.getElementById("manual-lng").value);
  if (!Number.isNaN(lat) && !Number.isNaN(lng)) {
    state.lat = lat;
    state.lng = lng;
    state.gpsMode = "Manual Testing";
    state.gpsTime = new Date().toLocaleTimeString();
    updateGpsBadge();
    refreshProximityAlerts();
    renderActiveFeature();
  }
};
document.getElementById("btn-terms-agree").onclick = saveProfileConfirmed;
document.getElementById("btn-terms-cancel").onclick = () => {
  document.getElementById("terms-modal").classList.add("hidden");
};
document.getElementById("btn-job-accept").onclick = () => showNotify("Incoming job accepted!");
document.getElementById("btn-job-decline").onclick = () => showNotify("Incoming job declined.");

checkBackend();
loadCachedGps();
updateGpsBadge();
renderNews();
addChatBubble("Hi! I'm StartAI. Ask me about any ReStart feature or help request.", "ai");