const Auth = {
  getToken() {
    return localStorage.getItem("parking_token");
  },
  getUser() {
    const raw = localStorage.getItem("parking_user");
    try {
      return raw ? JSON.parse(raw) : null;
    } catch {
      return null;
    }
  },
  saveSession(token, user) {
    localStorage.setItem("parking_token", token);
    localStorage.setItem("parking_user", JSON.stringify(user));
  },
  clearSession() {
    localStorage.removeItem("parking_token");
    localStorage.removeItem("parking_user");
  },
  hasPermission(perm) {
    const user = this.getUser();
    return Boolean(user && Array.isArray(user.permissions) && user.permissions.includes(perm));
  },
  isAdmin() {
    const user = this.getUser();
    return Boolean(user && user.role === "ADMIN");
  }
};

async function apiFetch(url, options = {}) {
  const headers = { ...(options.headers || {}) };
  const token = Auth.getToken();
  if (token) {
    headers["X-Auth-Token"] = token;
  }
  if (options.body && !headers["Content-Type"]) {
    headers["Content-Type"] = "application/json";
  }

  const response = await fetch(url, { ...options, headers });
  const text = await response.text();
  let data = {};
  try {
    data = text ? JSON.parse(text) : {};
  } catch {
    data = { error: text || "Unexpected server response." };
  }

  if (response.status === 401) {
    Auth.clearSession();
    if (!window.location.pathname.endsWith("/login.html")) {
      window.location.href = "/login.html";
    }
    throw new Error(data.error || "Session expired. Please login again.");
  }

  if (!response.ok) {
    throw new Error(data.error || `Request failed (${response.status})`);
  }
  return data;
}

function showAlert(elementId, message, type = "error") {
  const el = document.getElementById(elementId);
  if (!el) return;
  el.textContent = message;
  el.className = `alert show ${type}`;
}

function hideAlert(elementId) {
  const el = document.getElementById(elementId);
  if (!el) return;
  el.className = "alert";
  el.textContent = "";
}

function formatMoney(amount) {
  return `$${Number(amount || 0).toFixed(2)}`;
}

function escapeHtml(text) {
  return String(text ?? "")
    .replaceAll("&", "&amp;")
    .replaceAll("<", "&lt;")
    .replaceAll(">", "&gt;")
    .replaceAll('"', "&quot;")
    .replaceAll("'", "&#39;");
}

function renderNavbar(activePage) {
  const nav = document.getElementById("navbar");
  if (!nav) return;
  const user = Auth.getUser();
  if (!user) return;

  const links = [
    { href: "/dashboard.html", label: "Dashboard", key: "dashboard" },
    { href: "/park.html", label: "Park Vehicle", key: "park" },
    { href: "/unpark.html", label: "Unpark & Receipt", key: "unpark" },
    { href: "/slots.html", label: "Slots & Pricing", key: "slots" },
    { href: "/history.html", label: "Search & History", key: "history" }
  ];

  const isAttendant = user.role !== "ADMIN";
  nav.innerHTML = `
    <a class="brand" href="/dashboard.html">P MetroSmart Parking</a>
    <div class="nav-links">
      ${links
        .map(
          (l) =>
            `<a href="${l.href}" class="${l.key === activePage ? "active" : ""}">${l.label}</a>`
        )
        .join("")}
    </div>
    <div class="nav-user">
      <span>${escapeHtml(user.fullName)}</span>
      <span class="role-badge ${isAttendant ? "attendant" : ""}">${escapeHtml(user.roleDisplay)}</span>
      <button class="btn btn-secondary btn-sm" id="logoutBtn">Logout</button>
    </div>
  `;

  document.getElementById("logoutBtn").addEventListener("click", async () => {
    try {
      await apiFetch("/api/auth/logout", { method: "POST" });
    } catch {
      // Ignore logout network error
    }
    Auth.clearSession();
    window.location.href = "/login.html";
  });
}

async function requireAuth(activePage) {
  if (!Auth.getToken()) {
    window.location.href = "/login.html";
    return null;
  }
  try {
    const user = await apiFetch("/api/auth/me");
    Auth.saveSession(Auth.getToken(), user);
    renderNavbar(activePage);
    return user;
  } catch {
    Auth.clearSession();
    window.location.href = "/login.html";
    return null;
  }
}

// =========================================================================
// Page Controllers
// =========================================================================

function initLoginPage() {
  if (Auth.getToken()) {
    window.location.href = "/dashboard.html";
    return;
  }
  const form = document.getElementById("loginForm");
  document.getElementById("fillAdmin")?.addEventListener("click", () => {
    document.getElementById("username").value = "admin";
    document.getElementById("password").value = "admin123";
  });
  document.getElementById("fillAttendant")?.addEventListener("click", () => {
    document.getElementById("username").value = "attendant";
    document.getElementById("password").value = "att123";
  });

  form.addEventListener("submit", async (e) => {
    e.preventDefault();
    hideAlert("loginAlert");
    const username = document.getElementById("username").value.trim();
    const password = document.getElementById("password").value;
    if (!username || !password) {
      showAlert("loginAlert", "Please enter both username and password.");
      return;
    }
    try {
      const data = await apiFetch("/api/auth/login", {
        method: "POST",
        body: JSON.stringify({ username, password })
      });
      Auth.saveSession(data.token, data.user);
      window.location.href = "/dashboard.html";
    } catch (err) {
      showAlert("loginAlert", err.message);
    }
  });
}

async function initDashboardPage() {
  const user = await requireAuth("dashboard");
  if (!user) return;
  await loadDashboard();
  document.getElementById("refreshBtn")?.addEventListener("click", loadDashboard);
}

async function loadDashboard() {
  hideAlert("dashAlert");
  try {
    const data = await apiFetch("/api/dashboard");
    document.getElementById("kpiTotal").textContent = data.totalSlots;
    document.getElementById("kpiOccupied").textContent = data.occupiedSlots;
    document.getElementById("kpiFree").textContent = data.freeSlots;
    document.getElementById("kpiRevenue").textContent = formatMoney(data.todaysRevenue);
    document.getElementById("strategyBadge").textContent = `Pricing Mode: ${data.activeStrategy}`;

    const typeContainer = document.getElementById("typeBreakdown");
    typeContainer.innerHTML = data.slotTypeStats
      .map((item) => {
        const pct = item.total > 0 ? Math.round((item.occupied / item.total) * 100) : 0;
        return `
          <div class="type-row">
            <div class="type-row-header">
              <span>${escapeHtml(item.displayName)}</span>
              <strong>${item.occupied} / ${item.total} occupied (${pct}%)</strong>
            </div>
            <div class="progress-track">
              <div class="progress-fill" style="width:${pct}%"></div>
            </div>
          </div>
        `;
      })
      .join("");

    const gridContainer = document.getElementById("floorGridContainer");
    if (!data.floors.length) {
      gridContainer.innerHTML = "<p class='subtitle'>No floors configured yet.</p>";
      return;
    }

    gridContainer.innerHTML = data.floors
      .map(
        (floor) => `
        <div class="floor-block">
          <div class="floor-header">
            <h3>${escapeHtml(floor.floorName)} (Floor ${floor.floorNumber})</h3>
            <span class="subtitle">
              Free: <strong>${floor.freeSlots}</strong> |
              Occupied: <strong>${floor.occupiedSlots}</strong> |
              Reserved: <strong>${floor.reservedSlots}</strong> |
              Maintenance: <strong>${floor.maintenanceSlots}</strong>
            </span>
          </div>
          <div class="slot-grid">
            ${floor.slots
              .map(
                (slot) => `
                <div class="slot-tile ${escapeHtml(slot.cssClass)}">
                  <div class="slot-id">${escapeHtml(slot.slotId)}</div>
                  <div class="slot-meta">${escapeHtml(slot.slotTypeDisplay)}</div>
                  <div class="slot-meta"><strong>${escapeHtml(slot.statusDisplay)}</strong></div>
                  ${
                    slot.occupiedBy
                      ? `<div class="slot-meta">Plate: ${escapeHtml(slot.occupiedBy)}</div>`
                      : ""
                  }
                </div>
              `
              )
              .join("")}
          </div>
        </div>
      `
      )
      .join("");
  } catch (err) {
    showAlert("dashAlert", err.message);
  }
}

async function initParkPage() {
  const user = await requireAuth("park");
  if (!user) return;

  try {
    const slotsData = await apiFetch("/api/slots");
    const floorSelect = document.getElementById("preferredFloor");
    slotsData.floors.forEach((f) => {
      const opt = document.createElement("option");
      opt.value = f.floorNumber;
      opt.textContent = `${f.floorName} (${f.freeSlots} free)`;
      floorSelect.appendChild(opt);
    });
  } catch {
    // Non-fatal
  }

  const form = document.getElementById("parkForm");
  form.addEventListener("submit", async (e) => {
    e.preventDefault();
    hideAlert("parkAlert");

    const vehicleNumber = document.getElementById("vehicleNumber").value.trim().toUpperCase();
    const vehicleType = document.getElementById("vehicleType").value;
    const ownerName = document.getElementById("ownerName").value.trim();
    const preferredFloorVal = document.getElementById("preferredFloor").value;

    // Client-side validation
    if (!/^[A-Z0-9-\s]{3,20}$/.test(vehicleNumber)) {
      showAlert("parkAlert", "Vehicle number must be 3-20 alphanumeric characters or hyphens.");
      return;
    }
    if (ownerName.length < 2) {
      showAlert("parkAlert", "Owner name must be at least 2 characters.");
      return;
    }

    try {
      const payload = {
        vehicleNumber,
        vehicleType,
        ownerName,
        preferredFloor: preferredFloorVal ? Number(preferredFloorVal) : null
      };
      const res = await apiFetch("/api/park", {
        method: "POST",
        body: JSON.stringify(payload)
      });
      showAlert("parkAlert", `Allocated slot ${res.ticket.slotId} successfully!`, "success");
      renderTicketCard(res.ticket);
      form.reset();
    } catch (err) {
      showAlert("parkAlert", err.message);
    }
  });
}

function renderTicketCard(ticket) {
  const card = document.getElementById("ticketResult");
  card.classList.remove("hidden");
  document.getElementById("ticketDetails").innerHTML = `
    <div class="receipt-row"><span>Ticket ID</span><strong>${escapeHtml(ticket.ticketId)}</strong></div>
    <div class="receipt-row"><span>Vehicle No</span><strong>${escapeHtml(ticket.vehicleNumber)}</strong></div>
    <div class="receipt-row"><span>Vehicle Type</span><span>${escapeHtml(ticket.vehicleTypeDisplay)}</span></div>
    <div class="receipt-row"><span>Owner</span><span>${escapeHtml(ticket.ownerName)}</span></div>
    <div class="receipt-row"><span>Allocated Slot</span><strong>${escapeHtml(ticket.slotId)} (Floor ${ticket.floorNumber})</strong></div>
    <div class="receipt-row"><span>Entry Time</span><span>${escapeHtml(ticket.entryTime)}</span></div>
  `;
}

async function initUnparkPage() {
  const user = await requireAuth("unpark");
  if (!user) return;
  await refreshActiveParkedQuickList();

  const form = document.getElementById("unparkForm");
  form.addEventListener("submit", async (e) => {
    e.preventDefault();
    await performUnpark(document.getElementById("unparkQuery").value.trim());
  });
}

async function performUnpark(query) {
  hideAlert("unparkAlert");
  if (!query) {
    showAlert("unparkAlert", "Please enter a Ticket ID or Vehicle Number.");
    return;
  }
  try {
    const res = await apiFetch("/api/unpark", {
      method: "POST",
      body: JSON.stringify({ query })
    });
    showAlert("unparkAlert", res.message, "success");
    renderReceiptCard(res.receipt);
    document.getElementById("unparkQuery").value = "";
    await refreshActiveParkedQuickList();
  } catch (err) {
    showAlert("unparkAlert", err.message);
  }
}

async function refreshActiveParkedQuickList() {
  const tbody = document.getElementById("activeParkedBody");
  if (!tbody) return;
  try {
    const data = await apiFetch("/api/vehicles/parked");
    if (!data.vehicles.length) {
      tbody.innerHTML = `<tr><td colspan="6" class="subtitle">No vehicles are currently parked.</td></tr>`;
      return;
    }
    tbody.innerHTML = data.vehicles
      .map(
        (t) => `
        <tr>
          <td><strong>${escapeHtml(t.ticketId)}</strong></td>
          <td>${escapeHtml(t.vehicleNumber)}</td>
          <td>${escapeHtml(t.vehicleTypeDisplay)}</td>
          <td>${escapeHtml(t.slotId)}</td>
          <td>${escapeHtml(t.entryTime)}</td>
          <td>
            <button class="btn btn-danger btn-sm" onclick="performUnpark('${escapeHtml(t.ticketId)}')">Unpark</button>
          </td>
        </tr>
      `
      )
      .join("");
  } catch (err) {
    showAlert("unparkAlert", err.message);
  }
}

function renderReceiptCard(receipt) {
  const card = document.getElementById("receiptResult");
  card.classList.remove("hidden");
  document.getElementById("receiptDetails").innerHTML = `
    <div class="receipt-row"><span>Receipt ID</span><strong>${escapeHtml(receipt.receiptId)}</strong></div>
    <div class="receipt-row"><span>Ticket ID</span><span>${escapeHtml(receipt.ticketId)}</span></div>
    <div class="receipt-row"><span>Vehicle No</span><strong>${escapeHtml(receipt.vehicleNumber)}</strong></div>
    <div class="receipt-row"><span>Owner</span><span>${escapeHtml(receipt.ownerName)}</span></div>
    <div class="receipt-row"><span>Slot Freed</span><span>${escapeHtml(receipt.slotId)}</span></div>
    <div class="receipt-row"><span>Duration</span><span>${receipt.durationMinutes} min</span></div>
    <div class="receipt-row"><span>Pricing Rule</span><span>${escapeHtml(receipt.strategyUsed)}</span></div>
    <div class="receipt-row"><span>Exit Time</span><span>${escapeHtml(receipt.issuedAt)}</span></div>
    <div class="receipt-row receipt-total"><span>Total Paid</span><span>${formatMoney(receipt.amountPaid)}</span></div>
  `;
}

async function initSlotsPage() {
  const user = await requireAuth("slots");
  if (!user) return;

  const isAdmin = Auth.isAdmin();
  if (!isAdmin) {
    document.querySelectorAll(".admin-only").forEach((el) => el.classList.add("hidden"));
    document.getElementById("attendantNotice")?.classList.remove("hidden");
  }

  await loadSlotsAndPricing();

  document.getElementById("addFloorForm")?.addEventListener("submit", async (e) => {
    e.preventDefault();
    hideAlert("slotsAlert");
    const floorNumber = Number(document.getElementById("newFloorNumber").value);
    const floorName = document.getElementById("newFloorName").value.trim();
    if (!floorNumber || floorNumber <= 0) {
      showAlert("slotsAlert", "Floor number must be a positive integer.");
      return;
    }
    try {
      const res = await apiFetch("/api/floors", {
        method: "POST",
        body: JSON.stringify({ floorNumber, floorName })
      });
      showAlert("slotsAlert", res.message, "success");
      e.target.reset();
      await loadSlotsAndPricing();
    } catch (err) {
      showAlert("slotsAlert", err.message);
    }
  });

  document.getElementById("addSlotForm")?.addEventListener("submit", async (e) => {
    e.preventDefault();
    hideAlert("slotsAlert");
    const floorNumber = Number(document.getElementById("slotFloorSelect").value);
    const slotType = document.getElementById("newSlotType").value;
    try {
      const res = await apiFetch("/api/slots", {
        method: "POST",
        body: JSON.stringify({ floorNumber, slotType })
      });
      showAlert("slotsAlert", res.message, "success");
      await loadSlotsAndPricing();
    } catch (err) {
      showAlert("slotsAlert", err.message);
    }
  });

  document.getElementById("strategyForm")?.addEventListener("submit", async (e) => {
    e.preventDefault();
    hideAlert("pricingAlert");
    const strategy = document.getElementById("strategySelect").value;
    try {
      const res = await apiFetch("/api/pricing", {
        method: "PUT",
        body: JSON.stringify({ strategy })
      });
      showAlert("pricingAlert", `${res.message} Active: ${res.activeStrategy}`, "success");
      await loadSlotsAndPricing();
    } catch (err) {
      showAlert("pricingAlert", err.message);
    }
  });
}

async function loadSlotsAndPricing() {
  try {
    const [slotsData, pricingData] = await Promise.all([
      apiFetch("/api/slots"),
      apiFetch("/api/pricing")
    ]);

    const floorSelect = document.getElementById("slotFloorSelect");
    if (floorSelect) {
      floorSelect.innerHTML = slotsData.floors
        .map((f) => `<option value="${f.floorNumber}">${escapeHtml(f.floorName)} (Floor ${f.floorNumber})</option>`)
        .join("");
    }

    const isAdmin = Auth.isAdmin();
    const canMaintenance = Auth.hasPermission("MANAGE_MAINTENANCE");

    const floorsContainer = document.getElementById("slotsManagementContainer");
    floorsContainer.innerHTML = slotsData.floors
      .map(
        (floor) => `
        <div class="floor-block">
          <div class="floor-header">
            <h3>${escapeHtml(floor.floorName)} (Floor ${floor.floorNumber})</h3>
            ${
              isAdmin
                ? `<button class="btn btn-danger btn-sm" onclick="deleteFloor(${floor.floorNumber})">Remove Floor</button>`
                : ""
            }
          </div>
          <div class="table-wrap">
            <table>
              <thead>
                <tr>
                  <th>Slot ID</th>
                  <th>Type</th>
                  <th>Status</th>
                  <th>Parked Vehicle</th>
                  <th>Actions</th>
                </tr>
              </thead>
              <tbody>
                ${floor.slots
                  .map(
                    (s) => `
                  <tr>
                    <td><strong>${escapeHtml(s.slotId)}</strong></td>
                    <td>${escapeHtml(s.slotTypeDisplay)}</td>
                    <td><span class="pill ${escapeHtml(s.cssClass)}">${escapeHtml(s.statusDisplay)}</span></td>
                    <td>${s.occupiedBy ? escapeHtml(s.occupiedBy) : "-"}</td>
                    <td>
                      ${
                        s.status === "OCCUPIED"
                          ? `<span class="subtitle">Unpark to modify</span>`
                          : `
                        ${
                          s.status !== "FREE"
                            ? `<button class="btn btn-success btn-sm" onclick="setSlotStatus('${escapeHtml(s.slotId)}','FREE')">Mark Free</button>`
                            : ""
                        }
                        ${
                          s.status !== "RESERVED"
                            ? `<button class="btn btn-secondary btn-sm" onclick="setSlotStatus('${escapeHtml(s.slotId)}','RESERVED')">Reserve</button>`
                            : ""
                        }
                        ${
                          canMaintenance && s.status !== "MAINTENANCE"
                            ? `<button class="btn btn-secondary btn-sm" onclick="setSlotStatus('${escapeHtml(s.slotId)}','MAINTENANCE')">Maintenance</button>`
                            : ""
                        }
                        ${
                          isAdmin
                            ? `<button class="btn btn-danger btn-sm" onclick="deleteSlot('${escapeHtml(s.slotId)}')">Delete</button>`
                            : ""
                        }
                      `
                      }
                    </td>
                  </tr>
                `
                  )
                  .join("")}
              </tbody>
            </table>
          </div>
        </div>
      `
      )
      .join("");

    const strategySelect = document.getElementById("strategySelect");
    if (strategySelect) {
      strategySelect.value = pricingData.activeStrategy.includes("Peak") ? "PEAK" : "STANDARD";
    }

    const pricingBody = document.getElementById("pricingTableBody");
    pricingBody.innerHTML = pricingData.rates
      .map(
        (r) => `
        <tr>
          <td><strong>${escapeHtml(r.displayName)}</strong></td>
          <td>
            <input type="number" step="0.5" min="0.5" id="rate-${r.vehicleType}" value="${r.hourlyRate}" ${isAdmin ? "" : "disabled"} />
          </td>
          <td>
            <input type="number" step="0.5" min="0" id="min-${r.vehicleType}" value="${r.minimumCharge}" ${isAdmin ? "" : "disabled"} />
          </td>
          <td>
            ${
              isAdmin
                ? `<button class="btn btn-primary btn-sm" onclick="savePricing('${r.vehicleType}')">Save</button>`
                : `<span class="subtitle">Admin only</span>`
            }
          </td>
        </tr>
      `
      )
      .join("");
  } catch (err) {
    showAlert("slotsAlert", err.message);
  }
}

async function setSlotStatus(slotId, status) {
  hideAlert("slotsAlert");
  try {
    const res = await apiFetch("/api/slots/status", {
      method: "PATCH",
      body: JSON.stringify({ slotId, status })
    });
    showAlert("slotsAlert", res.message, "success");
    await loadSlotsAndPricing();
  } catch (err) {
    showAlert("slotsAlert", err.message);
  }
}

async function deleteSlot(slotId) {
  hideAlert("slotsAlert");
  try {
    const res = await apiFetch(`/api/slots?slotId=${encodeURIComponent(slotId)}`, { method: "DELETE" });
    showAlert("slotsAlert", res.message, "success");
    await loadSlotsAndPricing();
  } catch (err) {
    showAlert("slotsAlert", err.message);
  }
}

async function deleteFloor(floorNumber) {
  hideAlert("slotsAlert");
  try {
    const res = await apiFetch(`/api/floors?floorNumber=${floorNumber}`, { method: "DELETE" });
    showAlert("slotsAlert", res.message, "success");
    await loadSlotsAndPricing();
  } catch (err) {
    showAlert("slotsAlert", err.message);
  }
}

async function savePricing(vehicleType) {
  hideAlert("pricingAlert");
  const hourlyRate = Number(document.getElementById(`rate-${vehicleType}`).value);
  const minimumCharge = Number(document.getElementById(`min-${vehicleType}`).value);
  if (isNaN(hourlyRate) || hourlyRate <= 0 || isNaN(minimumCharge) || minimumCharge < 0) {
    showAlert("pricingAlert", "Hourly rate must be > 0 and minimum charge >= 0.");
    return;
  }
  try {
    const res = await apiFetch("/api/pricing", {
      method: "PUT",
      body: JSON.stringify({ vehicleType, hourlyRate, minimumCharge })
    });
    showAlert("pricingAlert", res.message, "success");
    await loadSlotsAndPricing();
  } catch (err) {
    showAlert("pricingAlert", err.message);
  }
}

async function initHistoryPage() {
  const user = await requireAuth("history");
  if (!user) return;

  await searchParked("");
  await loadHistory();

  document.getElementById("searchForm")?.addEventListener("submit", async (e) => {
    e.preventDefault();
    const q = document.getElementById("searchQuery").value.trim();
    await searchParked(q);
  });

  document.getElementById("historyFilterForm")?.addEventListener("submit", async (e) => {
    e.preventDefault();
    await loadHistory();
  });

  document.getElementById("clearFiltersBtn")?.addEventListener("click", async () => {
    document.getElementById("filterDate").value = "";
    document.getElementById("filterType").value = "ALL";
    await loadHistory();
  });
}

async function searchParked(query) {
  hideAlert("historyAlert");
  try {
    const data = await apiFetch(`/api/vehicles/search?q=${encodeURIComponent(query)}`);
    const tbody = document.getElementById("parkedSearchBody");
    if (!data.results.length) {
      tbody.innerHTML = `<tr><td colspan="6" class="subtitle">No matching parked vehicles found.</td></tr>`;
      return;
    }
    tbody.innerHTML = data.results
      .map(
        (t) => `
        <tr>
          <td><strong>${escapeHtml(t.ticketId)}</strong></td>
          <td>${escapeHtml(t.vehicleNumber)}</td>
          <td>${escapeHtml(t.vehicleTypeDisplay)}</td>
          <td>${escapeHtml(t.ownerName)}</td>
          <td>${escapeHtml(t.slotId)}</td>
          <td>${escapeHtml(t.entryTime)}</td>
        </tr>
      `
      )
      .join("");
  } catch (err) {
    showAlert("historyAlert", err.message);
  }
}

async function loadHistory() {
  hideAlert("historyAlert");
  const date = document.getElementById("filterDate").value;
  const vehicleType = document.getElementById("filterType").value;
  const params = new URLSearchParams();
  if (date) params.set("date", date);
  if (vehicleType && vehicleType !== "ALL") params.set("vehicleType", vehicleType);

  try {
    const data = await apiFetch(`/api/history?${params.toString()}`);
    document.getElementById("historyCount").textContent = data.count;
    document.getElementById("historyRevenue").textContent = formatMoney(data.filteredRevenue);
    const tbody = document.getElementById("historyTableBody");
    if (!data.records.length) {
      tbody.innerHTML = `<tr><td colspan="8" class="subtitle">No completed parking records match these filters.</td></tr>`;
      return;
    }
    tbody.innerHTML = data.records
      .map(
        (r) => `
        <tr>
          <td><strong>${escapeHtml(r.ticketId)}</strong></td>
          <td>${escapeHtml(r.vehicleNumber)}</td>
          <td>${escapeHtml(r.vehicleTypeDisplay)}</td>
          <td>${escapeHtml(r.ownerName)}</td>
          <td>${escapeHtml(r.slotId)}</td>
          <td>${escapeHtml(r.entryTime)}</td>
          <td>${escapeHtml(r.exitTime)}</td>
          <td><strong>${formatMoney(r.feePaid)}</strong></td>
        </tr>
      `
      )
      .join("");
  } catch (err) {
    showAlert("historyAlert", err.message);
  }
}
