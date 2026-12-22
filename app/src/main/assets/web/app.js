/* Mercadito · 100% Offline Real-Time Web App (no CDNs, in-memory Bearer auth) */
(function () {
  "use strict";

  const state = {
    token: null, // Strictly in JS memory (never localStorage)
    user: null,
    data: null,
    version: -1,
    online: true,
    pollTimer: null,
    tickTimer: null,
    activeTab: "pos", // pos | home | inventory | reports | settings
    settingsSubTab: 0, // 0 Ajustes | 1 Usuarios | 2 Negocio
    loginInfo: { businessName: "Mercadito", businessType: "", themeMode: "SYSTEM", users: [] },
    loginSelectedUser: "",
    loginError: "",
    // POS UI state
    cart: {}, // productId -> qty
    cartDiscount: 0,
    cartNote: "",
    posCategory: "Todas",
    posSearch: "",
    posSortByPrice: false,
    payExpanded: false,
    paymentMethod: "CASH",
    splitTransfer: "",
    // Inventory UI state
    invSearch: "",
    invCategory: "Todas",
    invLowOnly: false,
    // Reports UI state
    selectedDate: "",
    reportFilter: "ALL",
    reportSearch: "",
    // Local license clock offset
    serverNowOffset: 0
  };

  const ICONS = {
    pos: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="3" y="4" width="18" height="14" rx="2"/><path d="M7 8h10M7 12h4M15 12h2M8 21h8M12 18v3"/></svg>',
    home: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M3 10.5L12 3l9 7.5V20a1 1 0 0 1-1 1h-5v-6H9v6H4a1 1 0 0 1-1-1z"/></svg>',
    inventory: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M21 8l-9-5-9 5v8l9 5 9-5V8z"/><path d="M3 8l9 5 9-5M12 13v9"/></svg>',
    reports: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M4 20h16M7 16v-5M12 16V7M17 16v-3"/></svg>',
    settings: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="3"/><path d="M19.4 15a1.65 1.65 0 0 0 .33 1.82l.06.06a2 2 0 1 1-2.83 2.83l-.06-.06a1.65 1.65 0 0 0-1.82-.33 1.65 1.65 0 0 0-1 1.51V21a2 2 0 1 1-4 0v-.09a1.65 1.65 0 0 0-1-1.51 1.65 1.65 0 0 0-1.82.33l-.06.06a2 2 0 1 1-2.83-2.83l.06-.06a1.65 1.65 0 0 0 .33-1.82 1.65 1.65 0 0 0-1.51-1H3a2 2 0 1 1 0-4h.09a1.65 1.65 0 0 0 1.51-1 1.65 1.65 0 0 0-.33-1.82l-.06-.06a2 2 0 1 1 2.83-2.83l.06.06a1.65 1.65 0 0 0 1.82.33h.09a1.65 1.65 0 0 0 1-1.51V3a2 2 0 1 1 4 0v.09a1.65 1.65 0 0 0 1 1.51 1.65 1.65 0 0 0 1.82-.33l.06-.06a2 2 0 1 1 2.83 2.83l-.06.06a1.65 1.65 0 0 0-.33 1.82v.09a1.65 1.65 0 0 0 1.51 1H21a2 2 0 1 1 0 4h-.09a1.65 1.65 0 0 0-1.51 1z"/></svg>'
  };

  function esc(v) {
    return String(v == null ? "" : v)
      .replace(/&/g, "&amp;")
      .replace(/</g, "&lt;")
      .replace(/>/g, "&gt;")
      .replace(/"/g, "&quot;")
      .replace(/'/g, "&#39;");
  }

  function safeImgSrc(fileName) {
    const f = String(fileName || "").trim();
    if (!f || f.includes("/") || f.includes("\\") || f.includes("..")) return "";
    if (!/\.(jpe?g|png)$/i.test(f)) return "";
    return "/api/photos/" + encodeURIComponent(f);
  }

  function curCode() {
    return (state.data && state.data.settings && state.data.settings.currencySymbol === "USD") ? "USD" : "CUP";
  }

  function fmtMoney(n) {
    const val = Number(n || 0);
    const sign = val < 0 ? "-" : "";
    const abs = Math.abs(val).toLocaleString("en-US", { minimumFractionDigits: 2, maximumFractionDigits: 2 });
    return sign + abs + " " + curCode();
  }

  function fmtQty(n) {
    const v = Number(n || 0);
    if (Math.abs(v - Math.round(v)) < 0.001) return String(Math.round(v));
    return v.toFixed(2).replace(/\.?0+$/, "");
  }

  function fmtTime(ts) {
    if (!ts) return "—";
    const d = new Date(ts);
    return String(d.getHours()).padStart(2, "0") + ":" + String(d.getMinutes()).padStart(2, "0");
  }

  function fmtDateTime(ts) {
    if (!ts) return "—";
    const d = new Date(ts);
    return String(d.getDate()).padStart(2, "0") + "/" + String(d.getMonth() + 1).padStart(2, "0") + "/" + d.getFullYear() + " " + fmtTime(ts);
  }

  function fmtRemaining(ms) {
    if (ms == null) return "Sin fecha de caducidad";
    if (ms <= 0) return "Vencida";
    const s = Math.floor(ms / 1000);
    const d = Math.floor(s / 86400);
    const h = Math.floor((s % 86400) / 3600);
    const m = Math.floor((s % 3600) / 60);
    const sec = s % 60;
    if (d > 0) return d + "d " + h + "h " + m + "m";
    if (h > 0) return h + "h " + m + "m " + String(sec).padStart(2, "0") + "s";
    if (m > 0) return m + "m " + String(sec).padStart(2, "0") + "s";
    return sec + "s";
  }

  function shiftDate(key, delta) {
    const parts = String(key || "").split("-");
    const d = parts.length === 3 ? new Date(Number(parts[0]), Number(parts[1]) - 1, Number(parts[2])) : new Date();
    d.setDate(d.getDate() + delta);
    return d.getFullYear() + "-" + String(d.getMonth() + 1).padStart(2, "0") + "-" + String(d.getDate()).padStart(2, "0");
  }

  function applyTheme(mode) {
    let dark = false;
    if (mode === "DARK") dark = true;
    else if (mode === "SYSTEM") dark = window.matchMedia && window.matchMedia("(prefers-color-scheme: dark)").matches;
    document.documentElement.setAttribute("data-theme", dark ? "dark" : "light");
  }

  function toast(msg, isError) {
    const root = document.getElementById("toast-root");
    const el = document.createElement("div");
    el.className = "toast" + (isError ? " error" : "");
    el.textContent = msg;
    root.appendChild(el);
    setTimeout(() => { el.remove(); }, 3400);
  }

  async function api(path, options) {
    const opts = Object.assign({ method: "GET", headers: {} }, options || {});
    if (state.token) {
      opts.headers["Authorization"] = "Bearer " + state.token;
    }
    if (opts.json !== undefined) {
      opts.headers["Content-Type"] = "application/json";
      opts.body = JSON.stringify(opts.json);
      delete opts.json;
    }
    const res = await fetch(path, opts);
    if (res.status === 401 && path !== "/api/login") {
      forceLogout("Tu sesión expiró. Vuelve a iniciar sesión.");
      throw new Error("Sesión expirada");
    }
    const ct = res.headers.get("Content-Type") || "";
    if (!res.ok) {
      let msg = "Error en la operación";
      if (ct.includes("application/json")) {
        const err = await res.json().catch(() => ({}));
        if (err.error) msg = err.error;
      }
      throw new Error(msg);
    }
    if (ct.includes("application/json")) return await res.json();
    return await res.text();
  }

  function isAdmin() {
    return !!(state.user && state.user.role === "ADMIN");
  }

  function cartCount() {
    return Object.keys(state.cart).length;
  }

  function forceLogout(msg) {
    stopPolling();
    state.token = null;
    state.user = null;
    state.data = null;
    state.version = -1;
    state.cart = {};
    state.cartDiscount = 0;
    state.cartNote = "";
    state.activeTab = "pos";
    closeModal();
    if (msg) toast(msg, true);
    loadLoginInfo();
  }

  async function loadLoginInfo() {
    try {
      const info = await api("/api/login-users");
      state.loginInfo = info;
      applyTheme(info.themeMode || "SYSTEM");
      if (!state.loginSelectedUser && info.users && info.users.length) {
        state.loginSelectedUser = info.users[0].username;
      }
      state.online = true;
    } catch (_e) {
      state.online = false;
    }
    render();
  }

  async function refreshState(force) {
    if (!state.token) return;
    try {
      const lastDate = state.selectedDate || "";
      const v = force ? -1 : state.version;
      const q = "/api/state?version=" + encodeURIComponent(v) +
        (lastDate ? "&date=" + encodeURIComponent(lastDate) + "&lastDate=" + encodeURIComponent(force ? "" : lastDate) : "");
      const res = await api(q);
      state.online = true;
      if (res.nowMillis) state.serverNowOffset = res.nowMillis - Date.now();
      if (!res.unchanged) {
        state.version = res.version;
        state.data = res;
        state.user = res.currentUser;
        if (!state.selectedDate) state.selectedDate = res.selectedDateKey || res.todayKey;
        applyTheme(res.settings.themeMode);
        // Clamp cart quantities to live stock
        const byId = {};
        (res.products || []).forEach(p => { byId[p.id] = p; });
        Object.keys(state.cart).forEach(pid => {
          const p = byId[pid];
          if (!p || p.stock <= 0) delete state.cart[pid];
          else if (state.cart[pid] > p.stock) state.cart[pid] = p.stock;
        });
        render();
      } else {
        updateLiveIndicators();
      }
    } catch (_e) {
      state.online = false;
      updateLiveIndicators();
    }
  }

  function startPolling() {
    stopPolling();
    state.pollTimer = setInterval(() => {
      if (!state.token) return;
      // Avoid jarring full re-renders if user is actively typing in an input inside a modal
      if (document.getElementById("modal-root").children.length > 0) return;
      const active = document.activeElement;
      if (active && (active.tagName === "INPUT" || active.tagName === "TEXTAREA" || active.tagName === "SELECT")) {
        // Still update silently in background without wiping focus unless unchanged=false
        return;
      }
      refreshState(false);
    }, 1800);
    state.tickTimer = setInterval(() => {
      const el = document.getElementById("license-countdown-text");
      if (el && state.data && state.data.settings && state.data.settings.licenseExpiresAt) {
        const now = Date.now() + state.serverNowOffset;
        el.textContent = fmtRemaining(Math.max(0, state.data.settings.licenseExpiresAt - now));
      }
    }, 1000);
  }

  function stopPolling() {
    if (state.pollTimer) { clearInterval(state.pollTimer); state.pollTimer = null; }
    if (state.tickTimer) { clearInterval(state.tickTimer); state.tickTimer = null; }
  }

  function updateLiveIndicators() {
    document.querySelectorAll("[data-live-pill]").forEach(el => {
      el.className = "live-pill" + (state.online ? "" : " offline");
      el.innerHTML = '<span class="live-dot' + (state.online ? "" : " offline") + '"></span>' +
        (state.online ? "En línea · tiempo real" : "Reconectando...");
    });
  }

  function openModal(html, onBind) {
    const root = document.getElementById("modal-root");
    root.innerHTML = '<div class="modal-backdrop" id="modal-backdrop"><div class="modal-card">' + html + '</div></div>';
    root.querySelector("#modal-backdrop").addEventListener("click", (e) => {
      if (e.target.id === "modal-backdrop") closeModal();
    });
    if (typeof onBind === "function") onBind(root);
  }

  function closeModal() {
    document.getElementById("modal-root").innerHTML = "";
  }

  function confirmLogout() {
    if (cartCount() > 0) {
      openModal(
        '<h3 class="modal-title">¿Salir del perfil?</h3>' +
        '<p class="muted">Tienes productos en el ticket sin cobrar. Si sales ahora se vaciará el ticket.</p>' +
        '<div class="modal-actions">' +
        '<button class="btn btn-outline" id="dlg-cancel">Cancelar</button>' +
        '<button class="btn btn-danger-solid" id="dlg-confirm">Salir</button>' +
        '</div>',
        (root) => {
          root.querySelector("#dlg-cancel").onclick = closeModal;
          root.querySelector("#dlg-confirm").onclick = async () => {
            closeModal();
            try { await api("/api/logout", { method: "POST" }); } catch (_e) {}
            forceLogout("");
          };
        }
      );
    } else {
      api("/api/logout", { method: "POST" }).catch(() => {});
      forceLogout("");
    }
  }

  /* ===================== RENDERERS ===================== */

  function render() {
    const app = document.getElementById("app");
    if (!state.token || !state.data) {
      app.innerHTML = renderLogin();
      bindLogin();
      return;
    }
    const admin = isAdmin();
    if (!admin) state.activeTab = "pos";

    let content = "";
    switch (state.activeTab) {
      case "home": content = renderHome(); break;
      case "inventory": content = renderInventory(); break;
      case "reports": content = renderReports(); break;
      case "settings": content = renderSettings(); break;
      default: content = renderPos(); break;
    }

    const tabs = admin ? [
      { id: "pos", label: "Caja", icon: ICONS.pos },
      { id: "home", label: "Inicio", icon: ICONS.home },
      { id: "inventory", label: "Inventario", icon: ICONS.inventory },
      { id: "reports", label: "Reportes", icon: ICONS.reports },
      { id: "settings", label: "Ajustes", icon: ICONS.settings }
    ] : [];

    const railHtml = admin ? (
      '<nav class="nav-rail" aria-label="Navegación principal">' +
      '<div class="rail-brand">M</div>' +
      tabs.map(t =>
        '<button class="rail-btn' + (state.activeTab === t.id ? " active" : "") + '" data-tab="' + t.id + '">' +
        t.icon + '<span>' + t.label + '</span></button>'
      ).join("") +
      '<div class="rail-spacer"></div>' +
      '<span class="live-dot' + (state.online ? "" : " offline") + '" title="Sincronización en tiempo real"></span>' +
      '</nav>'
    ) : "";

    const bottomNavHtml = admin ? (
      '<nav class="bottom-nav"><div class="bottom-nav-inner">' +
      tabs.map(t =>
        '<button class="rail-btn' + (state.activeTab === t.id ? " active" : "") + '" data-tab="' + t.id + '">' +
        t.icon + '<span>' + t.label + '</span></button>'
      ).join("") +
      '</div></nav>'
    ) : "";

    app.innerHTML = '<div class="app-shell">' + railHtml + '<main class="main-area">' + content + '</main></div>' + bottomNavHtml;

    app.querySelectorAll("[data-tab]").forEach(btn => {
      btn.onclick = () => {
        state.activeTab = btn.getAttribute("data-tab");
        render();
      };
    });

    if (state.activeTab === "pos") bindPos();
    else if (state.activeTab === "home") bindHome();
    else if (state.activeTab === "inventory") bindInventory();
    else if (state.activeTab === "reports") bindReports();
    else if (state.activeTab === "settings") bindSettings();
  }

  /* ----- LOGIN ----- */
  function renderLogin() {
    const users = state.loginInfo.users || [];
    return '<div class="login-shell"><div class="login-card">' +
      '<div class="login-brand">' +
      '<div class="brand-badge">M</div>' +
      '<div><h1 class="login-title">' + esc(state.loginInfo.businessName || "Mercadito") + '</h1>' +
      '<p class="login-sub">Versión web local · Sin Internet (WiFi)</p></div></div>' +
      (users.length ? (
        '<div class="tiny" style="font-weight:700">Selecciona tu perfil</div>' +
        '<div class="user-grid">' +
        users.map(u =>
          '<button type="button" class="user-chip' + (state.loginSelectedUser === u.username ? " selected" : "") + '" data-pick-user="' + esc(u.username) + '">' +
          '<strong>' + esc(u.displayName) + '</strong>' +
          '<small>' + (u.role === "ADMIN" ? "Administrador" : "Dependiente") + '</small></button>'
        ).join("") + '</div>'
      ) : '') +
      '<form id="login-form">' +
      '<div class="field"><label>Usuario</label>' +
      '<input class="input" id="login-username" value="' + esc(state.loginSelectedUser) + '" placeholder="Tu usuario" autocomplete="username" required /></div>' +
      '<div class="field"><label>Contraseña</label>' +
      '<input class="input" id="login-password" type="password" placeholder="••••" autocomplete="current-password" required /></div>' +
      (state.loginError ? '<p style="color:var(--error);font-size:13px;font-weight:600;margin:4px 0 10px">' + esc(state.loginError) + '</p>' : '') +
      '<button type="submit" class="btn btn-primary btn-block">Entrar a Mercadito</button>' +
      '</form>' +
      '<div style="margin-top:14px;display:flex;justify-content:center">' +
      '<span class="live-pill' + (state.online ? "" : " offline") + '">' +
      '<span class="live-dot' + (state.online ? "" : " offline") + '"></span>' +
      (state.online ? "Conectado al teléfono" : "Sin conexión con el teléfono") +
      '</span></div></div></div>';
  }

  function bindLogin() {
    document.querySelectorAll("[data-pick-user]").forEach(btn => {
      btn.onclick = () => {
        state.loginSelectedUser = btn.getAttribute("data-pick-user");
        document.getElementById("login-username").value = state.loginSelectedUser;
        document.querySelectorAll("[data-pick-user]").forEach(b => b.classList.toggle("selected", b === btn));
        document.getElementById("login-password").focus();
      };
    });
    document.getElementById("login-form").onsubmit = async (e) => {
      e.preventDefault();
      state.loginError = "";
      const username = document.getElementById("login-username").value.trim();
      const password = document.getElementById("login-password").value;
      try {
        const res = await api("/api/login", { method: "POST", json: { username, password } });
        state.token = res.token;
        state.user = res.user;
        state.selectedDate = "";
        state.activeTab = "pos";
        await refreshState(true);
        startPolling();
      } catch (err) {
        state.loginError = err.message || "Credenciales incorrectas";
        render();
      }
    };
  }

  /* ----- POS (CAJA) ----- */
  function computeCartTotals() {
    const byId = {};
    (state.data.products || []).forEach(p => { byId[p.id] = p; });
    const lines = [];
    let subtotal = 0;
    Object.keys(state.cart).forEach(pid => {
      const p = byId[pid];
      const qty = state.cart[pid];
      if (!p || qty <= 0) return;
      const lineTotal = p.salePrice * qty;
      subtotal += lineTotal;
      lines.push({ product: p, qty, lineTotal });
    });
    const discount = isAdmin() ? Math.min(Math.max(0, Number(state.cartDiscount || 0)), subtotal) : 0;
    const total = Math.max(0, subtotal - discount);
    return { lines, subtotal, discount, total };
  }

  function renderPos() {
    const d = state.data;
    const isOpen = !!d.activeCashSession;
    const admin = isAdmin();
    const categories = ["Todas"].concat((d.categories || []).map(c => c.name));
    const q = state.posSearch.trim().toLowerCase();
    let products = (d.products || []).filter(p => {
      const okCat = state.posCategory === "Todas" || p.category === state.posCategory;
      const okQ = !q || p.name.toLowerCase().includes(q) || p.category.toLowerCase().includes(q);
      return okCat && okQ;
    });
    products = products.slice().sort((a, b) => state.posSortByPrice ? a.salePrice - b.salePrice : a.name.localeCompare(b.name, "es"));

    const { lines, subtotal, discount, total } = computeCartTotals();
    const methodLabel = state.paymentMethod === "TRANSFER" ? "Transferencia" : state.paymentMethod === "MIXED" ? "Mixto" : "Efectivo";

    const cartHtml = '<aside class="pos-cart">' +
      '<div class="pos-cart-header">' +
      '<div class="row-between">' +
      '<div style="min-width:0">' +
      '<div style="font-weight:800;font-size:17px;white-space:nowrap;overflow:hidden;text-overflow:ellipsis">' + esc(d.settings.businessName) + '</div>' +
      '<div class="tiny" style="color:' + (isOpen ? "var(--positive)" : "var(--error)") + ';font-weight:700">' +
      (admin ? "Admin: " : "Dependiente: ") + esc(d.currentUser.displayName) +
      (isOpen ? " · Abierta " + fmtTime(d.activeCashSession.openedAt) : " · Caja cerrada") +
      '</div></div>' +
      '<span data-live-pill class="live-pill' + (state.online ? "" : " offline") + '">' +
      '<span class="live-dot' + (state.online ? "" : " offline") + '"></span>' + (state.online ? "En vivo" : "...") + '</span>' +
      '</div>' +
      '<div class="row" style="margin-top:10px;gap:8px">' +
      '<button class="btn ' + (isOpen ? "btn-soft" : "btn-positive") + ' btn-sm" style="flex:1" id="pos-register-btn">' +
      (isOpen ? "Cerrar caja" : "Abrir Caja") + '</button>' +
      '<button class="btn btn-outline btn-sm" id="pos-logout-btn">Salir</button>' +
      '</div></div>' +
      '<div class="pos-cart-lines">' +
      (lines.length === 0 ? '<div class="muted" style="text-align:center;padding:36px 14px">Toca un producto para agregarlo al ticket de venta.</div>' :
        lines.map(l =>
          '<div class="cart-line">' +
          '<div class="cart-line-top">' +
          '<div><div class="cart-line-name">' + esc(l.product.name) + '</div>' +
          '<div class="tiny">' + fmtMoney(l.product.salePrice) + ' / ' + esc(l.product.unit) + '</div></div>' +
          '<button class="btn btn-sm btn-danger" data-rm="' + l.product.id + '" aria-label="Quitar">✕</button></div>' +
          '<div class="cart-line-bottom">' +
          '<div class="stepper">' +
          '<button data-dec="' + l.product.id + '">−</button>' +
          '<span>' + fmtQty(l.qty) + '</span>' +
          '<button data-inc="' + l.product.id + '">+</button></div>' +
          '<strong>' + fmtMoney(l.lineTotal) + '</strong></div></div>'
        ).join("")
      ) + '</div>' +
      '<div class="pos-cart-footer">' +
      (lines.length > 0 ? (
        '<div class="pay-collapse">' +
        '<button type="button" class="pay-toggle-btn" id="pos-pay-toggle">' +
        '<span>Pago: ' + esc(methodLabel) + '</span><span>' + (state.payExpanded ? "▲" : "▼") + '</span></button>' +
        (state.payExpanded ? (
          '<div class="pay-methods">' +
          ["CASH", "TRANSFER", "MIXED"].map(m =>
            '<button type="button" class="chip' + (state.paymentMethod === m ? " active" : "") + '" style="text-align:center;padding:0 6px;font-size:12px" data-pay="' + m + '">' +
            (m === "CASH" ? "Efectivo" : m === "TRANSFER" ? "Transf." : "Mixto") + '</button>'
          ).join("") + '</div>' +
          (state.paymentMethod === "MIXED" ? (
            '<div class="row" style="margin-top:8px;gap:8px">' +
            '<div class="field" style="flex:1;margin:0"><label>Transferencia</label>' +
            '<input class="input" id="pos-split-transfer" type="number" min="0" step="0.01" value="' + esc(state.splitTransfer) + '" placeholder="0.00"/></div>' +
            '<div class="field" style="flex:1;margin:0"><label>Efectivo</label>' +
            '<input class="input" disabled value="' + fmtMoney(Math.max(0, total - Number(state.splitTransfer || 0))) + '"/></div></div>'
          ) : '')
        ) : '') + '</div>' +
        (admin ? '<div class="row" style="gap:8px"><input class="input" id="pos-discount" type="number" min="0" step="0.01" placeholder="Descuento (' + curCode() + ')" value="' + (state.cartDiscount > 0 ? esc(state.cartDiscount) : "") + '" style="min-height:38px"/>' +
          '<input class="input" id="pos-note" placeholder="Nota ticket" value="' + esc(state.cartNote) + '" style="min-height:38px"/></div>' :
          '<input class="input" id="pos-note" placeholder="Nota opcional del ticket" value="' + esc(state.cartNote) + '" style="min-height:38px"/>'
        )
      ) : '') +
      '<div class="row-between"><div><div class="tiny">' + (discount > 0 ? 'Subtotal ' + fmtMoney(subtotal) + ' · Desc. ' + fmtMoney(discount) : 'Total a cobrar') + '</div>' +
      '<div style="font-size:22px;font-weight:900;color:var(--primary)">' + fmtMoney(total) + '</div></div>' +
      (lines.length > 0 ? '<button class="btn btn-outline btn-sm" id="pos-clear-btn">Vaciar</button>' : '') + '</div>' +
      '<button class="btn btn-primary btn-block" id="pos-checkout-btn"' + (lines.length === 0 || !isOpen ? " disabled" : "") + '>Cobrar ' + fmtMoney(total) + '</button>' +
      '</div></aside>';

    const catalogHtml = '<section class="pos-catalog">' +
      '<div class="row wrap" style="gap:8px">' +
      '<input class="input" id="pos-search" placeholder="Buscar producto..." value="' + esc(state.posSearch) + '" style="flex:1;min-width:180px"/>' +
      '<button class="btn btn-outline" id="pos-sort-btn">' + (state.posSortByPrice ? "Precio ↑" : "A–Z") + '</button>' +
      '</div>' +
      '<div class="chip-row">' +
      categories.map(c => '<button class="chip' + (state.posCategory === c ? " active" : "") + '" data-pos-cat="' + esc(c) + '">' + esc(c) + '</button>').join("") +
      '</div>' +
      (!isOpen ? '<div class="closed-banner"><span><strong>Caja cerrada.</strong> Abre la caja para comenzar a vender.</span><button class="btn btn-positive btn-sm" id="pos-banner-open">Abrir Caja</button></div>' : '') +
      '<div class="pos-grid">' +
      (products.length === 0 ? '<div class="muted" style="grid-column:1/-1;padding:30px;text-align:center">No hay productos que coincidan.</div>' :
        products.map(p => {
          const inCart = state.cart[p.id] || 0;
          const img = safeImgSrc(p.imageFileName);
          const stockClass = p.stock <= 0 ? "out" : p.isLowStock ? "low" : "";
          return '<button type="button" class="prod-tile' + (img ? " has-photo" : "") + (inCart > 0 ? " in-cart" : "") + (p.stock <= 0 ? " out" : "") + '" data-add="' + p.id + '">' +
            (img ? '<img class="prod-tile-bg" src="' + img + '" alt="" loading="lazy"/><div class="prod-tile-scrim"></div>' : '') +
            (inCart > 0 ? '<span class="prod-tile-qty">' + fmtQty(inCart) + '</span>' : '') +
            '<div class="prod-tile-body">' +
            '<span class="stock-pill ' + stockClass + '">' + (p.stock <= 0 ? "Agotado" : fmtQty(p.stock) + " " + esc(p.unit)) + '</span>' +
            '<div><div class="prod-tile-name">' + esc(p.name) + '</div>' +
            '<div class="prod-tile-cat">' + esc(p.category) + '</div></div></div>' +
            '<div class="prod-tile-footer"><span>' + fmtMoney(p.salePrice) + '</span><span>/' + esc(p.unit) + '</span></div></button>';
        }).join("")
      ) + '</div></section>';

    return '<div class="pos-layout">' + cartHtml + catalogHtml + '</div>';
  }

  function bindPos() {
    const isOpen = !!state.data.activeCashSession;
    document.getElementById("pos-logout-btn").onclick = confirmLogout;
    document.getElementById("pos-register-btn").onclick = () => isOpen ? openCloseRegisterModal() : openStartRegisterModal();
    const bannerOpen = document.getElementById("pos-banner-open");
    if (bannerOpen) bannerOpen.onclick = openStartRegisterModal;

    const search = document.getElementById("pos-search");
    search.oninput = () => {
      state.posSearch = search.value;
      const pos = search.selectionStart;
      render();
      const s2 = document.getElementById("pos-search");
      if (s2) { s2.focus(); s2.setSelectionRange(pos, pos); }
    };
    document.getElementById("pos-sort-btn").onclick = () => { state.posSortByPrice = !state.posSortByPrice; render(); };
    document.querySelectorAll("[data-pos-cat]").forEach(b => {
      b.onclick = () => { state.posCategory = b.getAttribute("data-pos-cat"); render(); };
    });
    document.querySelectorAll("[data-add]").forEach(b => {
      b.onclick = () => {
        if (!isOpen) { openStartRegisterModal(); return; }
        const pid = Number(b.getAttribute("data-add"));
        const p = (state.data.products || []).find(x => x.id === pid);
        if (!p || p.stock <= 0) { toast("Producto agotado.", true); return; }
        const next = (state.cart[pid] || 0) + 1;
        if (next > p.stock + 0.0001) { toast("Stock máximo disponible: " + fmtQty(p.stock) + " " + p.unit, true); return; }
        state.cart[pid] = next;
        render();
      };
    });
    document.querySelectorAll("[data-inc]").forEach(b => {
      b.onclick = () => {
        const pid = Number(b.getAttribute("data-inc"));
        const p = (state.data.products || []).find(x => x.id === pid);
        if (!p) return;
        const next = (state.cart[pid] || 0) + 1;
        if (next > p.stock + 0.0001) { toast("Stock máximo: " + fmtQty(p.stock), true); return; }
        state.cart[pid] = next;
        render();
      };
    });
    document.querySelectorAll("[data-dec]").forEach(b => {
      b.onclick = () => {
        const pid = Number(b.getAttribute("data-dec"));
        const next = (state.cart[pid] || 0) - 1;
        if (next <= 0.0001) delete state.cart[pid]; else state.cart[pid] = next;
        render();
      };
    });
    document.querySelectorAll("[data-rm]").forEach(b => {
      b.onclick = () => { delete state.cart[Number(b.getAttribute("data-rm"))]; render(); };
    });
    const clearBtn = document.getElementById("pos-clear-btn");
    if (clearBtn) clearBtn.onclick = () => { state.cart = {}; state.cartDiscount = 0; state.cartNote = ""; state.paymentMethod = "CASH"; state.splitTransfer = ""; render(); };

    const payToggle = document.getElementById("pos-pay-toggle");
    if (payToggle) payToggle.onclick = () => { state.payExpanded = !state.payExpanded; render(); };
    document.querySelectorAll("[data-pay]").forEach(b => {
      b.onclick = () => { state.paymentMethod = b.getAttribute("data-pay"); render(); };
    });
    const splitEl = document.getElementById("pos-split-transfer");
    if (splitEl) splitEl.oninput = () => { state.splitTransfer = splitEl.value; };
    const discEl = document.getElementById("pos-discount");
    if (discEl) discEl.onchange = () => { state.cartDiscount = Number(discEl.value || 0); render(); };
    const noteEl = document.getElementById("pos-note");
    if (noteEl) noteEl.oninput = () => { state.cartNote = noteEl.value; };

    const checkoutBtn = document.getElementById("pos-checkout-btn");
    if (checkoutBtn) checkoutBtn.onclick = async () => {
      const items = Object.keys(state.cart).map(pid => ({ productId: Number(pid), quantity: state.cart[pid] }));
      if (!items.length) return;
      checkoutBtn.disabled = true;
      try {
        const res = await api("/api/sales", {
          method: "POST",
          json: {
            items,
            discountAmount: isAdmin() ? Number(state.cartDiscount || 0) : 0,
            note: state.cartNote,
            paymentMethod: state.paymentMethod,
            transferAmount: Number(state.splitTransfer || 0)
          }
        });
        state.cart = {};
        state.cartDiscount = 0;
        state.cartNote = "";
        state.paymentMethod = "CASH";
        state.splitTransfer = "";
        state.payExpanded = false;
        toast(res.message || "Venta registrada");
        await refreshState(true);
        if (res.ticket) openTicketModal(res.ticket);
      } catch (err) {
        toast(err.message, true);
        checkoutBtn.disabled = false;
      }
    };
  }

  function openStartRegisterModal() {
    openModal(
      '<h3 class="modal-title">Abrir Caja</h3>' +
      '<div class="field"><label>Fondo inicial en efectivo (' + curCode() + ')</label>' +
      '<input class="input" id="reg-open-cash" type="number" min="0" step="0.01" value="0"/></div>' +
      '<div class="field"><label>Nota opcional</label><input class="input" id="reg-open-note" placeholder="Ej. Turno mañana"/></div>' +
      '<div class="modal-actions">' +
      '<button class="btn btn-outline" id="reg-cancel">Cancelar</button>' +
      '<button class="btn btn-positive" id="reg-save">Abrir Caja</button></div>',
      (root) => {
        root.querySelector("#reg-cancel").onclick = closeModal;
        root.querySelector("#reg-save").onclick = async () => {
          try {
            await api("/api/register/open", {
              method: "POST",
              json: {
                openingCash: Number(root.querySelector("#reg-open-cash").value || 0),
                note: root.querySelector("#reg-open-note").value.trim()
              }
            });
            closeModal();
            toast("Caja abierta correctamente.");
            await refreshState(true);
          } catch (err) { toast(err.message, true); }
        };
      }
    );
  }

  function openCloseRegisterModal() {
    const pv = state.data.shiftPreview || {};
    openModal(
      '<h3 class="modal-title">Cerrar Caja</h3>' +
      '<div class="stack" style="gap:8px;margin-bottom:12px">' +
      '<div class="list-item"><span>Fondo inicial</span><strong>' + fmtMoney(pv.openingCash) + '</strong></div>' +
      '<div class="list-item"><span>Ventas del turno (' + (pv.saleTicketsCount || 0) + ' tickets)</span><strong>' + fmtMoney(pv.totalSales) + '</strong></div>' +
      '<div class="list-item"><span>Efectivo esperado en caja</span><strong style="color:var(--positive)">' + fmtMoney(pv.expectedCash) + '</strong></div>' +
      '<div class="list-item"><span>Transferencias recibidas</span><strong>' + fmtMoney(pv.transferSales) + '</strong></div>' +
      '</div>' +
      '<div class="field"><label>Efectivo contado físicamente (' + curCode() + ')</label>' +
      '<input class="input" id="reg-counted" type="number" min="0" step="0.01" placeholder="Opcional"/></div>' +
      '<div class="field"><label>Nota de cierre</label><input class="input" id="reg-close-note" placeholder="Observaciones"/></div>' +
      '<div class="modal-actions">' +
      '<button class="btn btn-outline" id="reg-cancel">Cancelar</button>' +
      '<button class="btn btn-primary" id="reg-save">Confirmar Cierre</button></div>',
      (root) => {
        root.querySelector("#reg-cancel").onclick = closeModal;
        root.querySelector("#reg-save").onclick = async () => {
          const rawCounted = root.querySelector("#reg-counted").value;
          try {
            const res = await api("/api/register/close", {
              method: "POST",
              json: {
                openingCash: pv.openingCash || 0,
                countedCash: rawCounted !== "" ? Number(rawCounted) : null,
                note: root.querySelector("#reg-close-note").value.trim()
              }
            });
            closeModal();
            toast("Cierre de caja guardado.");
            await refreshState(true);
          } catch (err) { toast(err.message, true); }
        };
      }
    );
  }

  function openTicketModal(ticket) {
    const itemsHtml = (ticket.items || []).map(it =>
      '<div class="row-between" style="font-size:13px"><span>' + fmtQty(it.quantity) + '× ' + esc(it.name) + '</span><strong>' + fmtMoney(it.lineTotal) + '</strong></div>'
    ).join("");
    openModal(
      '<h3 class="modal-title">Ticket ' + esc(ticket.ticketNumber) + '</h3>' +
      '<div class="muted" style="margin-bottom:8px">' + fmtDateTime(ticket.timestamp) + ' · ' + esc(ticket.cashierName) + '</div>' +
      '<div class="stack" style="gap:6px;padding:12px;background:var(--surface-low);border-radius:12px;border:1px solid var(--border)">' +
      itemsHtml +
      '<hr style="border:none;border-top:1px dashed var(--border);margin:4px 0"/>' +
      '<div class="row-between"><strong>TOTAL</strong><strong style="font-size:18px;color:var(--primary)">' + fmtMoney(ticket.total) + '</strong></div>' +
      '<div class="tiny">Método: ' + esc(ticket.paymentMethodLabel) + ' · Efectivo: ' + fmtMoney(ticket.cashAmount) + ' · Transf.: ' + fmtMoney(ticket.transferAmount) + '</div>' +
      (ticket.note ? '<div class="tiny">Nota: ' + esc(ticket.note) + '</div>' : '') +
      '</div>' +
      '<div class="modal-actions">' +
      '<button class="btn btn-outline" id="tk-close">Cerrar</button>' +
      '<button class="btn btn-primary" id="tk-print">Imprimir Ticket</button></div>',
      (root) => {
        root.querySelector("#tk-close").onclick = closeModal;
        root.querySelector("#tk-print").onclick = () => printTicket(ticket);
      }
    );
  }

  function printTicket(ticket) {
    const s = state.data.settings;
    const pr = document.getElementById("print-root");
    pr.innerHTML = '<div class="print-ticket">' +
      '<div style="text-align:center"><strong>' + esc(s.businessName) + '</strong><br/>' +
      (s.address ? esc(s.address) + '<br/>' : '') +
      (s.phone ? 'Tel: ' + esc(s.phone) + '<br/>' : '') +
      'Ticket ' + esc(ticket.ticketNumber) + ' · ' + fmtDateTime(ticket.timestamp) + '<br/>' +
      'Cajero: ' + esc(ticket.cashierName) + '</div>' +
      '<div class="print-hr"></div>' +
      (ticket.items || []).map(it =>
        '<div style="display:flex;justify-content:space-between"><span>' + fmtQty(it.quantity) + 'x ' + esc(it.name) + '</span><span>' + fmtMoney(it.lineTotal) + '</span></div>'
      ).join("") +
      '<div class="print-hr"></div>' +
      '<div style="display:flex;justify-content:space-between"><strong>TOTAL</strong><strong>' + fmtMoney(ticket.total) + '</strong></div>' +
      '<div>Pago: ' + esc(ticket.paymentMethodLabel) + '</div>' +
      '<div>Efectivo: ' + fmtMoney(ticket.cashAmount) + ' / Transf: ' + fmtMoney(ticket.transferAmount) + '</div>' +
      (ticket.note ? '<div>Nota: ' + esc(ticket.note) + '</div>' : '') +
      '<div class="print-hr"></div><div style="text-align:center">¡Gracias por su compra!</div></div>';
    window.print();
  }

  /* ----- HOME (INICIO) ----- */
  function renderHome() {
    const d = state.data;
    const ts = d.todaySummary || {};
    const ov = d.overview || {};
    const lowStock = (d.products || []).filter(p => p.isLowStock).slice(0, 6);
    const movs = (d.todayMovements || []).slice(0, 8);
    return '<div class="page-wrap stack">' +
      '<div class="page-header">' +
      '<div><h1 class="page-title">' + esc(d.settings.businessName) + '</h1>' +
      '<p class="page-sub">Resumen en tiempo real · ' + esc(d.todayKey) + '</p></div>' +
      '<div class="header-actions">' +
      '<span data-live-pill class="live-pill' + (state.online ? "" : " offline") + '"><span class="live-dot' + (state.online ? "" : " offline") + '"></span>' + (state.online ? "En línea · tiempo real" : "Reconectando...") + '</span>' +
      '<button class="btn btn-primary btn-sm" id="home-new-prod">+ Nuevo producto</button>' +
      '</div></div>' +
      '<div class="hero">' +
      '<div class="hero-label">Ganancia neta de hoy</div>' +
      '<div class="hero-amount">' + fmtMoney(ts.netProfit) + '</div>' +
      '<div class="hero-stats">' +
      '<div class="hero-stat"><small>Ventas hoy</small><strong>' + fmtMoney(ts.salesRevenue) + '</strong></div>' +
      '<div class="hero-stat"><small>Mermas hoy</small><strong>' + fmtMoney(ts.shrinkageCost) + '</strong></div>' +
      '<div class="hero-stat"><small>Margen neto</small><strong>' + Math.round(ts.profitMarginPercent || 0) + '%</strong></div>' +
      '</div></div>' +
      '<div class="card">' +
      '<div class="row-between"><h2 class="card-title" style="margin:0">Dinero total en caja hoy</h2>' +
      '<strong style="font-size:20px;color:var(--primary)">' + fmtMoney(ts.salesRevenue) + '</strong></div>' +
      '<div class="split-bar">' +
      '<div class="split-pill"><small>Efectivo</small><strong>' + fmtMoney(ts.cashSales) + '</strong></div>' +
      '<div class="split-pill"><small>Transferencia</small><strong>' + fmtMoney(ts.transferSales) + '</strong></div>' +
      '</div></div>' +
      '<div class="grid-4">' +
      '<div class="kpi-card"><div class="kpi-label">Productos</div><div class="kpi-value">' + (ov.productCount || 0) + '</div></div>' +
      '<div class="kpi-card"><div class="kpi-label">Stock bajo</div><div class="kpi-value warn">' + (ov.lowStockCount || 0) + '</div></div>' +
      '<div class="kpi-card"><div class="kpi-label">Valor inventario</div><div class="kpi-value">' + fmtMoney(ov.inventoryCostValue) + '</div></div>' +
      '<div class="kpi-card"><div class="kpi-label">Ganancia potencial</div><div class="kpi-value pos">' + fmtMoney(ov.potentialProfit) + '</div></div>' +
      '</div>' +
      '<div class="card"><h2 class="card-title">Acciones rápidas</h2><div class="row wrap">' +
      '<button class="btn btn-primary" data-home-move="SALE">Registrar venta</button>' +
      '<button class="btn btn-positive" data-home-move="RESTOCK">Entrada / Surtido</button>' +
      '<button class="btn btn-outline" data-home-move="ADJUSTMENT_OUT">Rebaja manual</button>' +
      '<button class="btn btn-danger" data-home-move="SHRINKAGE">Registrar merma</button>' +
      '</div></div>' +
      '<div class="grid-2">' +
      '<div class="card"><h2 class="card-title">Alertas de stock bajo</h2>' +
      (lowStock.length === 0 ? '<p class="muted">Todo el inventario tiene buen nivel.</p>' :
        '<div class="stack" style="gap:8px">' + lowStock.map(p =>
          '<div class="list-item"><div><strong>' + esc(p.name) + '</strong><div class="tiny">' + fmtQty(p.stock) + ' / mín. ' + fmtQty(p.minStock) + ' ' + esc(p.unit) + '</div></div>' +
          '<button class="btn btn-soft btn-sm" data-restock="' + p.id + '">Surtir</button></div>'
        ).join("") + '</div>'
      ) + '</div>' +
      '<div class="card"><h2 class="card-title">Movimientos recientes de hoy</h2>' +
      (movs.length === 0 ? '<p class="muted">Aún no hay movimientos hoy.</p>' :
        '<div class="stack" style="gap:8px">' + movs.map(m =>
          '<div class="list-item"><div><strong>' + esc(m.productName) + '</strong> <span class="badge ' + (m.type === "SALE" ? "sale" : m.type === "SHRINKAGE" ? "shrink" : "primary") + '">' + esc(m.typeBadge) + '</span>' +
          '<div class="tiny">' + fmtTime(m.timestamp) + ' · ' + fmtQty(m.quantity) + ' ' + esc(m.unit) + (m.performedBy ? ' · ' + esc(m.performedBy) : '') + '</div></div>' +
          '<strong>' + fmtMoney(m.totalAmount) + '</strong></div>'
        ).join("") + '</div>'
      ) + '</div></div></div>';
  }

  function bindHome() {
    document.getElementById("home-new-prod").onclick = () => openProductModal(null);
    document.querySelectorAll("[data-home-move]").forEach(b => {
      b.onclick = () => openMovementModal(null, b.getAttribute("data-home-move"));
    });
    document.querySelectorAll("[data-restock]").forEach(b => {
      b.onclick = () => {
        const p = (state.data.products || []).find(x => x.id === Number(b.getAttribute("data-restock")));
        if (p) openMovementModal(p, "RESTOCK");
      };
    });
  }

  /* ----- INVENTORY (INVENTARIO) ----- */
  function renderInventory() {
    const d = state.data;
    const cats = ["Todas"].concat((d.categories || []).map(c => c.name));
    const q = state.invSearch.trim().toLowerCase();
    const list = (d.products || []).filter(p => {
      const okQ = !q || p.name.toLowerCase().includes(q) || p.category.toLowerCase().includes(q);
      const okC = state.invCategory === "Todas" || p.category === state.invCategory;
      const okL = !state.invLowOnly || p.isLowStock;
      return okQ && okC && okL;
    });
    return '<div class="page-wrap stack">' +
      '<div class="page-header">' +
      '<div><h1 class="page-title">Inventario</h1><p class="page-sub">' + (d.products || []).length + ' producto(s) registrados</p></div>' +
      '<div class="header-actions">' +
      '<button class="btn btn-outline btn-sm" id="inv-print-btn">Imprimir inventario</button>' +
      '<button class="btn btn-primary btn-sm" id="inv-add-btn">+ Nuevo producto</button>' +
      '</div></div>' +
      '<div class="card stack" style="gap:10px">' +
      '<div class="row wrap"><input class="input" id="inv-search" placeholder="Buscar producto o categoría..." value="' + esc(state.invSearch) + '" style="flex:1;min-width:200px"/>' +
      '<button class="chip' + (state.invLowOnly ? " active" : "") + '" id="inv-low-toggle">Solo stock bajo</button></div>' +
      '<div class="chip-row">' + cats.map(c => '<button class="chip' + (state.invCategory === c ? " active" : "") + '" data-inv-cat="' + esc(c) + '">' + esc(c) + '</button>').join("") + '</div>' +
      '</div>' +
      '<div class="grid-2">' +
      (list.length === 0 ? '<div class="card muted" style="grid-column:1/-1;text-align:center">No se encontraron productos.</div>' :
        list.map(p => {
          const img = safeImgSrc(p.imageFileName);
          return '<div class="prod-row">' +
            '<div class="prod-thumb">' + (img ? '<img src="' + img + '" alt=""/>' : esc(p.name.charAt(0).toUpperCase())) + '</div>' +
            '<div style="flex:1;min-width:0">' +
            '<div class="row-between"><strong style="font-size:15px">' + esc(p.name) + '</strong>' +
            '<span class="badge ' + (p.stock <= 0 ? "shrink" : p.isLowStock ? "warn" : "primary") + '">' + fmtQty(p.stock) + ' ' + esc(p.unit) + '</span></div>' +
            '<div class="tiny" style="margin:2px 0 6px">' + esc(p.category) + ' · Costo: ' + fmtMoney(p.costPrice) + ' · Venta: <strong>' + fmtMoney(p.salePrice) + '</strong> · Margen: ' + Math.round(p.marginPercent || 0) + '%</div>' +
            '<div class="row wrap" style="gap:6px">' +
            '<button class="btn btn-outline btn-sm" data-edit="' + p.id + '">Editar</button>' +
            '<button class="btn btn-positive btn-sm" data-mv-type="RESTOCK" data-mv-id="' + p.id + '">Surtir</button>' +
            '<button class="btn btn-soft btn-sm" data-mv-type="SALE" data-mv-id="' + p.id + '">Vender</button>' +
            '<button class="btn btn-danger btn-sm" data-mv-type="SHRINKAGE" data-mv-id="' + p.id + '">Merma</button>' +
            '</div></div></div>';
        }).join("")
      ) + '</div></div>';
  }

  function bindInventory() {
    document.getElementById("inv-add-btn").onclick = () => openProductModal(null);
    document.getElementById("inv-print-btn").onclick = printInventoryReport;
    document.getElementById("inv-low-toggle").onclick = () => { state.invLowOnly = !state.invLowOnly; render(); };
    const s = document.getElementById("inv-search");
    s.oninput = () => {
      state.invSearch = s.value;
      const p = s.selectionStart;
      render();
      const s2 = document.getElementById("inv-search");
      if (s2) { s2.focus(); s2.setSelectionRange(p, p); }
    };
    document.querySelectorAll("[data-inv-cat]").forEach(b => b.onclick = () => { state.invCategory = b.getAttribute("data-inv-cat"); render(); });
    document.querySelectorAll("[data-edit]").forEach(b => b.onclick = () => {
      const prod = (state.data.products || []).find(x => x.id === Number(b.getAttribute("data-edit")));
      if (prod) openProductModal(prod);
    });
    document.querySelectorAll("[data-mv-id]").forEach(b => b.onclick = () => {
      const prod = (state.data.products || []).find(x => x.id === Number(b.getAttribute("data-mv-id")));
      if (prod) openMovementModal(prod, b.getAttribute("data-mv-type"));
    });
  }

  function openProductModal(product) {
    const isEdit = !!product;
    const cats = (state.data.categories || []).map(c => c.name);
    const units = (state.data.units || []).map(u => u.name);
    let photoBase64 = "";
    let removePhoto = false;
    const existingImg = product ? safeImgSrc(product.imageFileName) : "";

    openModal(
      '<h3 class="modal-title">' + (isEdit ? "Editar producto" : "Nuevo producto") + '</h3>' +
      '<div class="field"><label>Foto del producto (opcional)</label>' +
      '<div class="row" style="gap:10px"><div class="prod-thumb" id="pm-preview">' + (existingImg ? '<img src="' + existingImg + '"/>' : "📷") + '</div>' +
      '<div class="stack" style="gap:6px;flex:1"><input type="file" id="pm-file" accept="image/*"/>' +
      (existingImg ? '<button type="button" class="btn btn-danger btn-sm" id="pm-rm-photo">Quitar foto</button>' : '') + '</div></div></div>' +
      '<div class="field"><label>Nombre</label><input class="input" id="pm-name" value="' + esc(product ? product.name : "") + '"/></div>' +
      '<div class="grid-2">' +
      '<div class="field"><label>Categoría</label><select class="select" id="pm-cat">' + cats.map(c => '<option' + (product && product.category === c ? " selected" : "") + '>' + esc(c) + '</option>').join("") + '</select></div>' +
      '<div class="field"><label>Unidad</label><select class="select" id="pm-unit">' + units.map(u => '<option' + (product && product.unit === u ? " selected" : "") + '>' + esc(u) + '</option>').join("") + '</select></div>' +
      '</div>' +
      '<div class="grid-2">' +
      '<div class="field"><label>Precio costo (' + curCode() + ')</label><input class="input" id="pm-cost" type="number" min="0" step="0.01" value="' + esc(product ? product.costPrice : "") + '"/></div>' +
      '<div class="field"><label>Precio venta (' + curCode() + ')</label><input class="input" id="pm-sale" type="number" min="0" step="0.01" value="' + esc(product ? product.salePrice : "") + '"/></div>' +
      '</div>' +
      '<div class="grid-2">' +
      (isEdit ? '' : '<div class="field"><label>Stock inicial</label><input class="input" id="pm-stock" type="number" min="0" step="0.01" value="0"/></div>') +
      '<div class="field"><label>Stock mínimo (alerta)</label><input class="input" id="pm-min" type="number" min="0" step="0.01" value="' + esc(product ? product.minStock : "5") + '"/></div>' +
      '</div>' +
      '<div class="field"><label>Notas</label><input class="input" id="pm-notes" value="' + esc(product ? product.notes : "") + '"/></div>' +
      '<div class="modal-actions">' +
      (isEdit ? '<button class="btn btn-danger" id="pm-del" style="margin-right:auto">Eliminar</button>' : '') +
      '<button class="btn btn-outline" id="pm-cancel">Cancelar</button>' +
      '<button class="btn btn-primary" id="pm-save">Guardar</button></div>',
      (root) => {
        root.querySelector("#pm-cancel").onclick = closeModal;
        const fileIn = root.querySelector("#pm-file");
        fileIn.onchange = () => {
          const f = fileIn.files && fileIn.files[0];
          if (!f) return;
          const reader = new FileReader();
          reader.onload = () => {
            photoBase64 = String(reader.result || "");
            removePhoto = false;
            root.querySelector("#pm-preview").innerHTML = '<img src="' + esc(photoBase64) + '"/>';
          };
          reader.readAsDataURL(f);
        };
        const rmBtn = root.querySelector("#pm-rm-photo");
        if (rmBtn) rmBtn.onclick = () => { removePhoto = true; photoBase64 = ""; root.querySelector("#pm-preview").textContent = "📷"; };
        const delBtn = root.querySelector("#pm-del");
        if (delBtn) delBtn.onclick = async () => {
          if (!confirm("¿Eliminar \"" + product.name + "\" del catálogo?")) return;
          try {
            await api("/api/products/" + product.id, { method: "DELETE" });
            closeModal(); toast("Producto eliminado."); await refreshState(true);
          } catch (err) { toast(err.message, true); }
        };
        root.querySelector("#pm-save").onclick = async () => {
          const payload = {
            name: root.querySelector("#pm-name").value.trim(),
            category: root.querySelector("#pm-cat").value,
            unit: root.querySelector("#pm-unit").value,
            costPrice: Number(root.querySelector("#pm-cost").value || 0),
            salePrice: Number(root.querySelector("#pm-sale").value || 0),
            minStock: Number(root.querySelector("#pm-min").value || 0),
            notes: root.querySelector("#pm-notes").value.trim(),
            photoBase64,
            removePhoto
          };
          if (!isEdit) payload.stock = Number(root.querySelector("#pm-stock").value || 0);
          try {
            if (isEdit) await api("/api/products/" + product.id, { method: "PUT", json: payload });
            else await api("/api/products", { method: "POST", json: payload });
            closeModal(); toast(isEdit ? "Producto actualizado." : "Producto guardado."); await refreshState(true);
          } catch (err) { toast(err.message, true); }
        };
      }
    );
  }

  function openMovementModal(product, initialType) {
    const prods = state.data.products || [];
    if (!prods.length) { toast("Primero agrega un producto.", true); return; }
    const selId = product ? product.id : prods[0].id;
    const shrinkReasons = state.data.shrinkageReasons || [];
    const reduceReasons = state.data.reduceReasons || [];
    openModal(
      '<h3 class="modal-title">Registrar movimiento</h3>' +
      '<div class="field"><label>Producto</label><select class="select" id="mv-prod">' +
      prods.map(p => '<option value="' + p.id + '"' + (p.id === selId ? " selected" : "") + '>' + esc(p.name) + ' (' + fmtQty(p.stock) + ' ' + esc(p.unit) + ')</option>').join("") + '</select></div>' +
      '<div class="field"><label>Tipo</label><select class="select" id="mv-type">' +
      '<option value="SALE"' + (initialType === "SALE" ? " selected" : "") + '>Venta</option>' +
      '<option value="RESTOCK"' + (initialType === "RESTOCK" ? " selected" : "") + '>Entrada / Surtido</option>' +
      '<option value="ADJUSTMENT_OUT"' + (initialType === "ADJUSTMENT_OUT" ? " selected" : "") + '>Rebaja manual</option>' +
      '<option value="SHRINKAGE"' + (initialType === "SHRINKAGE" ? " selected" : "") + '>Merma</option>' +
      '<option value="ADJUSTMENT_IN"' + (initialType === "ADJUSTMENT_IN" ? " selected" : "") + '>Ajuste positivo</option>' +
      '</select></div>' +
      '<div class="field"><label>Cantidad</label><input class="input" id="mv-qty" type="number" min="0.01" step="0.01" value="1"/></div>' +
      '<div class="field" id="mv-reason-wrap"><label>Motivo / nota</label><select class="select" id="mv-reason-sel"></select>' +
      '<input class="input" id="mv-reason" placeholder="Detalle opcional" style="margin-top:6px"/></div>' +
      '<div class="modal-actions"><button class="btn btn-outline" id="mv-cancel">Cancelar</button>' +
      '<button class="btn btn-primary" id="mv-save">Guardar</button></div>',
      (root) => {
        const typeEl = root.querySelector("#mv-type");
        const reasonSel = root.querySelector("#mv-reason-sel");
        function syncReasons() {
          const t = typeEl.value;
          const list = t === "SHRINKAGE" ? shrinkReasons : t === "ADJUSTMENT_OUT" ? reduceReasons : [];
          reasonSel.style.display = list.length ? "block" : "none";
          reasonSel.innerHTML = list.map(r => '<option>' + esc(r) + '</option>').join("");
        }
        typeEl.onchange = syncReasons;
        syncReasons();
        root.querySelector("#mv-cancel").onclick = closeModal;
        root.querySelector("#mv-save").onclick = async () => {
          const t = typeEl.value;
          const txt = root.querySelector("#mv-reason").value.trim();
          const reason = txt || (reasonSel.style.display !== "none" ? reasonSel.value : "");
          try {
            const res = await api("/api/movements", {
              method: "POST",
              json: {
                productId: Number(root.querySelector("#mv-prod").value),
                type: t,
                quantity: Number(root.querySelector("#mv-qty").value || 0),
                reason,
                dateKey: state.selectedDate || state.data.todayKey
              }
            });
            closeModal(); toast(res.message); await refreshState(true);
          } catch (err) { toast(err.message, true); }
        };
      }
    );
  }

  /* ----- REPORTS (REPORTES) ----- */
  function renderReports() {
    const d = state.data;
    const s = d.selectedDaySummary || {};
    const trend = d.weeklyTrend || [];
    const maxTrend = Math.max(1, ...trend.map(p => Math.max(p.sales || 0, Math.abs(p.netProfit || 0), p.shrinkage || 0)));
    const shrink = d.selectedDayShrinkageByReason || [];
    const top = d.selectedDayTopProducts || [];
    const closures = d.selectedDayClosures || [];
    const q = state.reportSearch.trim().toLowerCase();
    const movs = (d.selectedDayMovements || []).filter(m => {
      const okType = state.reportFilter === "ALL" || m.type === state.reportFilter;
      const okQ = !q || m.productName.toLowerCase().includes(q) || (m.reason || "").toLowerCase().includes(q);
      return okType && okQ;
    });

    const chartSvg = '<svg viewBox="0 0 420 150" style="width:100%;height:150px;display:block">' +
      trend.map((pt, idx) => {
        const x = 18 + idx * 58;
        const hSales = Math.max(2, ((pt.sales || 0) / maxTrend) * 105);
        const hNet = Math.max(2, (Math.max(0, pt.netProfit || 0) / maxTrend) * 105);
        const hSh = Math.max(2, ((pt.shrinkage || 0) / maxTrend) * 105);
        return '<rect x="' + x + '" y="' + (120 - hSales) + '" width="12" height="' + hSales + '" rx="3" fill="var(--primary)"/>' +
          '<rect x="' + (x + 14) + '" y="' + (120 - hNet) + '" width="12" height="' + hNet + '" rx="3" fill="var(--positive)"/>' +
          '<rect x="' + (x + 28) + '" y="' + (120 - hSh) + '" width="12" height="' + hSh + '" rx="3" fill="var(--error)"/>' +
          '<text x="' + (x + 20) + '" y="138" font-size="11" fill="var(--muted)" text-anchor="middle">' + esc(pt.label) + '</text>';
      }).join("") + '</svg>';

    return '<div class="page-wrap stack">' +
      '<div class="page-header">' +
      '<div><h1 class="page-title">Reportes</h1><p class="page-sub">Análisis financiero y cierres de caja</p></div>' +
      '<div class="header-actions">' +
      '<button class="btn btn-outline btn-sm" id="rep-prev">◀</button>' +
      '<input type="date" class="input" id="rep-date" value="' + esc(d.selectedDateKey) + '" style="width:auto;min-height:36px"/>' +
      '<button class="btn btn-outline btn-sm" id="rep-next">▶</button>' +
      '<button class="btn btn-primary btn-sm" id="rep-print">Imprimir</button>' +
      '</div></div>' +
      '<div class="grid-4">' +
      '<div class="kpi-card"><div class="kpi-label">Ventas</div><div class="kpi-value">' + fmtMoney(s.salesRevenue) + '</div><div class="tiny">Efectivo: ' + fmtMoney(s.cashSales) + ' · Transf.: ' + fmtMoney(s.transferSales) + '</div></div>' +
      '<div class="kpi-card"><div class="kpi-label">Ganancia bruta</div><div class="kpi-value pos">' + fmtMoney(s.grossProfit) + '</div></div>' +
      '<div class="kpi-card"><div class="kpi-label">Mermas</div><div class="kpi-value err">' + fmtMoney(s.shrinkageCost) + '</div></div>' +
      '<div class="kpi-card"><div class="kpi-label">Ganancia neta</div><div class="kpi-value pos">' + fmtMoney(s.netProfit) + '</div></div>' +
      '</div>' +
      '<div class="grid-2">' +
      '<div class="card"><h2 class="card-title">Tendencia últimos 7 días</h2>' + chartSvg +
      '<div class="row wrap tiny" style="margin-top:6px"><span style="color:var(--primary)">■ Ventas</span><span style="color:var(--positive)">■ Ganancia neta</span><span style="color:var(--error)">■ Mermas</span></div></div>' +
      '<div class="card"><h2 class="card-title">Desglose de mermas</h2>' +
      (shrink.length === 0 ? '<p class="muted">Sin mermas registradas este día.</p>' :
        shrink.map(r => '<div style="margin-bottom:8px"><div class="row-between"><span>' + esc(r.reason) + ' (' + r.count + ')</span><strong>' + fmtMoney(r.cost) + '</strong></div>' +
          '<div class="bar-track"><div class="bar-fill" style="width:' + Math.round((r.share || 0) * 100) + '%"></div></div></div>').join("")
      ) + '</div></div>' +
      '<div class="grid-2">' +
      '<div class="card"><h2 class="card-title">Productos más vendidos</h2>' +
      (top.length === 0 ? '<p class="muted">Sin ventas este día.</p>' :
        '<div class="stack" style="gap:8px">' + top.map(t =>
          '<div class="list-item"><div><strong>' + esc(t.productName) + '</strong><div class="tiny">' + fmtQty(t.quantity) + ' ' + esc(t.unit) + '</div></div><strong>' + fmtMoney(t.revenue) + '</strong></div>'
        ).join("") + '</div>'
      ) + '</div>' +
      '<div class="card"><h2 class="card-title">Cierres de caja del día</h2>' +
      (closures.length === 0 ? '<p class="muted">Sin cierres de caja en esta fecha.</p>' :
        '<div class="stack" style="gap:8px">' + closures.map(c =>
          '<div class="list-item"><div><strong>' + fmtTime(c.closedAt) + ' · ' + esc(c.closedByName) + '</strong><div class="tiny">Ventas: ' + fmtMoney(c.totalSales) + ' · Dif.: ' + fmtMoney(c.difference) + '</div></div>' +
          '<button class="btn btn-soft btn-sm" data-closure="' + c.id + '">Ver</button></div>'
        ).join("") + '</div>'
      ) + '</div></div>' +
      '<div class="card stack" style="gap:10px">' +
      '<div class="row-between wrap"><h2 class="card-title" style="margin:0">Movimientos del día (' + movs.length + ')</h2>' +
      '<div class="row wrap">' +
      '<select class="select" id="rep-filter" style="width:auto;min-height:36px">' +
      '<option value="ALL"' + (state.reportFilter === "ALL" ? " selected" : "") + '>Todos</option>' +
      '<option value="SALE"' + (state.reportFilter === "SALE" ? " selected" : "") + '>Ventas</option>' +
      '<option value="RESTOCK"' + (state.reportFilter === "RESTOCK" ? " selected" : "") + '>Entradas</option>' +
      '<option value="ADJUSTMENT_OUT"' + (state.reportFilter === "ADJUSTMENT_OUT" ? " selected" : "") + '>Rebajas</option>' +
      '<option value="SHRINKAGE"' + (state.reportFilter === "SHRINKAGE" ? " selected" : "") + '>Mermas</option>' +
      '</select>' +
      '<input class="input" id="rep-search" placeholder="Filtrar..." value="' + esc(state.reportSearch) + '" style="width:180px;min-height:36px"/></div></div>' +
      (movs.length === 0 ? '<p class="muted">No hay movimientos para mostrar.</p>' :
        '<div class="stack" style="gap:8px">' + movs.map(m =>
          '<div class="list-item"><div><strong>' + esc(m.productName) + '</strong> <span class="badge ' + (m.type === "SALE" ? "sale" : m.type === "SHRINKAGE" ? "shrink" : "primary") + '">' + esc(m.typeBadge) + '</span>' +
          '<div class="tiny">' + fmtTime(m.timestamp) + ' · ' + fmtQty(m.quantity) + ' ' + esc(m.unit) + ' · ' + esc(m.paymentMethodLabel || "") + (m.reason ? ' · ' + esc(m.reason) : '') + (m.performedBy ? ' · ' + esc(m.performedBy) : '') + '</div></div>' +
          '<div class="row"><strong>' + fmtMoney(m.totalAmount) + '</strong><button class="btn btn-danger btn-sm" data-undo="' + m.id + '">Revertir</button></div></div>'
        ).join("") + '</div>'
      ) + '</div></div>';
  }

  function bindReports() {
    document.getElementById("rep-prev").onclick = () => { state.selectedDate = shiftDate(state.data.selectedDateKey, -1); refreshState(true); };
    document.getElementById("rep-next").onclick = () => { state.selectedDate = shiftDate(state.data.selectedDateKey, 1); refreshState(true); };
    document.getElementById("rep-date").onchange = (e) => { state.selectedDate = e.target.value; refreshState(true); };
    document.getElementById("rep-print").onclick = printDailyReport;
    document.getElementById("rep-filter").onchange = (e) => { state.reportFilter = e.target.value; render(); };
    document.getElementById("rep-search").oninput = (e) => { state.reportSearch = e.target.value; render(); };
    document.querySelectorAll("[data-undo]").forEach(b => b.onclick = async () => {
      if (!confirm("¿Revertir y eliminar este movimiento?")) return;
      try { await api("/api/movements/" + b.getAttribute("data-undo"), { method: "DELETE" }); toast("Movimiento revertido."); await refreshState(true); }
      catch (err) { toast(err.message, true); }
    });
    document.querySelectorAll("[data-closure]").forEach(b => b.onclick = () => {
      const c = (state.data.selectedDayClosures || []).find(x => x.id === Number(b.getAttribute("data-closure")));
      if (!c) return;
      openModal(
        '<h3 class="modal-title">Cierre de caja · ' + fmtDateTime(c.closedAt) + '</h3>' +
        '<div class="stack" style="gap:6px">' +
        '<div class="list-item"><span>Responsable</span><strong>' + esc(c.closedByName) + '</strong></div>' +
        '<div class="list-item"><span>Ventas</span><strong>' + fmtMoney(c.totalSales) + '</strong></div>' +
        '<div class="list-item"><span>Ganancia neta</span><strong style="color:var(--positive)">' + fmtMoney(c.netProfit) + '</strong></div>' +
        '<div class="list-item"><span>Esperado en caja</span><strong>' + fmtMoney(c.expectedCash) + '</strong></div>' +
        '<div class="list-item"><span>Contado</span><strong>' + (c.countedCash != null ? fmtMoney(c.countedCash) : "—") + '</strong></div>' +
        '<div class="list-item"><span>Diferencia</span><strong>' + fmtMoney(c.difference) + '</strong></div>' +
        '</div><div class="modal-actions"><button class="btn btn-primary" id="cl-ok">Cerrar</button></div>',
        (r) => { r.querySelector("#cl-ok").onclick = closeModal; }
      );
    });
  }

  function printDailyReport() {
    const d = state.data;
    const s = d.selectedDaySummary || {};
    const pr = document.getElementById("print-root");
    pr.innerHTML = '<div class="print-report"><h2>' + esc(d.settings.businessName) + ' — Reporte diario (' + esc(d.selectedDateKey) + ')</h2>' +
      '<p>Ventas: <strong>' + fmtMoney(s.salesRevenue) + '</strong> (Efectivo: ' + fmtMoney(s.cashSales) + ' · Transf.: ' + fmtMoney(s.transferSales) + ') | Mermas: <strong>' + fmtMoney(s.shrinkageCost) + '</strong> | Ganancia neta: <strong>' + fmtMoney(s.netProfit) + '</strong></p>' +
      '<table><thead><tr><th>Hora</th><th>Producto</th><th>Tipo</th><th>Cantidad</th><th>Total</th><th>Pago</th></tr></thead><tbody>' +
      (d.selectedDayMovements || []).map(m =>
        '<tr><td>' + fmtTime(m.timestamp) + '</td><td>' + esc(m.productName) + '</td><td>' + esc(m.typeLabel) + '</td><td>' + fmtQty(m.quantity) + ' ' + esc(m.unit) + '</td><td>' + fmtMoney(m.totalAmount) + '</td><td>' + esc(m.paymentMethodLabel || "") + '</td></tr>'
      ).join("") + '</tbody></table></div>';
    window.print();
  }

  function printInventoryReport() {
    const d = state.data;
    const pr = document.getElementById("print-root");
    pr.innerHTML = '<div class="print-report"><h2>' + esc(d.settings.businessName) + ' — Inventario actual (' + esc(d.todayKey) + ')</h2>' +
      '<table><thead><tr><th>Producto</th><th>Categoría</th><th>Stock</th><th>Costo</th><th>Venta</th></tr></thead><tbody>' +
      (d.products || []).map(p =>
        '<tr><td>' + esc(p.name) + '</td><td>' + esc(p.category) + '</td><td>' + fmtQty(p.stock) + ' ' + esc(p.unit) + '</td><td>' + fmtMoney(p.costPrice) + '</td><td>' + fmtMoney(p.salePrice) + '</td></tr>'
      ).join("") + '</tbody></table></div>';
    window.print();
  }

  /* ----- SETTINGS / USERS / BUSINESS ----- */
  function renderSettings() {
    const d = state.data;
    const s = d.settings;
    let body = "";
    if (state.settingsSubTab === 0) {
      body = '<div class="grid-2">' +
        '<div class="card stack">' +
        '<h2 class="card-title">Licencia de Mercadito</h2>' +
        '<div class="list-item"><div><strong>' + esc(s.licensePlanLabel) + '</strong>' +
        '<div class="tiny" id="license-countdown-text">' + (s.licenseIsPro ? "Sin fecha de caducidad" : fmtRemaining(s.licenseRemainingMillis)) + '</div></div>' +
        '<span class="badge primary">' + (s.licenseIsPro ? "PRO" : "ACTIVA") + '</span></div>' +
        '<button class="btn btn-soft btn-block" id="set-renew-btn">Renovar licencia</button>' +
        '</div>' +
        '<div class="card stack">' +
        '<h2 class="card-title">Apariencia y moneda</h2>' +
        '<div class="row">' +
        ["SYSTEM", "LIGHT", "DARK"].map(m =>
          '<button class="chip' + (s.themeMode === m ? " active" : "") + '" style="flex:1" data-theme-set="' + m + '">' +
          (m === "SYSTEM" ? "Sistema" : m === "LIGHT" ? "Claro" : "Oscuro") + '</button>'
        ).join("") + '</div>' +
        '<div class="row">' +
        ["CUP", "USD"].map(c =>
          '<button class="chip' + (s.currencySymbol === c ? " active" : "") + '" style="flex:1" data-cur-set="' + c + '">' +
          (c === "CUP" ? "CUP · Peso cubano" : "USD · Dólar") + '</button>'
        ).join("") + '</div></div>' +
        '<div class="card stack">' +
        '<h2 class="card-title">Copia de seguridad local</h2>' +
        '<p class="muted">Descarga un respaldo JSON completo con productos, fotos, movimientos y usuarios.</p>' +
        '<button class="btn btn-primary" id="set-backup-btn">Descargar respaldo JSON</button>' +
        '</div>' +
        '<div class="card stack">' +
        '<h2 class="card-title">Sincronización web en tiempo real</h2>' +
        '<p class="muted">Todo cambio realizado aquí se guarda directamente en el teléfono y se refleja al instante en los demás dispositivos conectados por WiFi local.</p>' +
        '<span data-live-pill class="live-pill' + (state.online ? "" : " offline") + '"><span class="live-dot' + (state.online ? "" : " offline") + '"></span>' + (state.online ? "En línea · tiempo real" : "Reconectando...") + '</span>' +
        '</div></div>';
    } else if (state.settingsSubTab === 1) {
      body = '<div class="card stack">' +
        '<div class="row-between"><h2 class="card-title" style="margin:0">Usuarios y perfiles</h2>' +
        '<div class="row"><button class="btn btn-outline btn-sm" id="usr-logout">Salir</button>' +
        '<button class="btn btn-primary btn-sm" id="usr-add">+ Dependiente</button></div></div>' +
        '<div class="stack" style="gap:8px">' +
        (d.users || []).map(u =>
          '<div class="list-item"><div><strong>' + esc(u.displayName) + '</strong> <span class="badge ' + (u.role === "ADMIN" ? "primary" : "sale") + '">' + (u.role === "ADMIN" ? "Admin" : "Dependiente") + '</span>' +
          (u.isActive ? '' : ' <span class="badge shrink">Desactivado</span>') +
          '<div class="tiny">@' + esc(u.username) + '</div></div>' +
          '<div class="row"><button class="btn btn-outline btn-sm" data-usr-edit="' + u.id + '">Editar</button>' +
          (u.id !== d.currentUser.id ? '<button class="btn btn-danger btn-sm" data-usr-del="' + u.id + '">Eliminar</button>' : '') +
          '</div></div>'
        ).join("") + '</div></div>';
    } else {
      body = '<div class="grid-2">' +
        '<div class="card stack"><h2 class="card-title">Datos del negocio</h2>' +
        '<div class="field"><label>Nombre</label><input class="input" id="biz-name" value="' + esc(s.businessName) + '"/></div>' +
        '<div class="field"><label>Tipo de negocio</label><select class="select" id="biz-type">' + (d.businessTypes || []).map(t => '<option' + (s.businessType === t ? " selected" : "") + '>' + esc(t) + '</option>').join("") + '</select></div>' +
        '<div class="field"><label>Propietario</label><input class="input" id="biz-owner" value="' + esc(s.ownerName) + '"/></div>' +
        '<div class="field"><label>Teléfono</label><input class="input" id="biz-phone" value="' + esc(s.phone) + '"/></div>' +
        '<div class="field"><label>Dirección</label><input class="input" id="biz-addr" value="' + esc(s.address) + '"/></div>' +
        '<button class="btn btn-primary" id="biz-save">Guardar cambios</button></div>' +
        '<div class="stack">' +
        '<div class="card stack"><h2 class="card-title">Categorías</h2>' +
        '<div class="row"><input class="input" id="cat-new" placeholder="Nueva categoría"/><button class="btn btn-primary btn-sm" id="cat-add">Agregar</button></div>' +
        '<div class="row wrap">' + (d.categories || []).map(c =>
          '<span class="badge primary" style="gap:6px;padding:6px 10px">' + esc(c.name) +
          ' <button type="button" data-cat-del="' + c.id + '" style="border:none;background:none;color:inherit;cursor:pointer;font-weight:900">✕</button></span>'
        ).join("") + '</div></div>' +
        '<div class="card stack"><h2 class="card-title">Unidades de medida</h2>' +
        '<div class="row"><input class="input" id="unit-new" placeholder="Ej. saco, galón"/><button class="btn btn-primary btn-sm" id="unit-add">Agregar</button></div>' +
        '<div class="row wrap">' + (d.units || []).map(u =>
          '<span class="badge" style="gap:6px;padding:6px 10px">' + esc(u.name) +
          ' <button type="button" data-unit-del="' + u.id + '" style="border:none;background:none;color:inherit;cursor:pointer;font-weight:900">✕</button></span>'
        ).join("") + '</div></div></div></div>';
    }

    return '<div class="page-wrap stack">' +
      '<div class="page-header"><div><h1 class="page-title">Ajustes</h1><p class="page-sub">Configuración completa sincronizada con el teléfono</p></div></div>' +
      '<div class="seg-row">' +
      '<button class="seg-btn' + (state.settingsSubTab === 0 ? " active" : "") + '" data-sub="0">Ajustes</button>' +
      '<button class="seg-btn' + (state.settingsSubTab === 1 ? " active" : "") + '" data-sub="1">Usuarios</button>' +
      '<button class="seg-btn' + (state.settingsSubTab === 2 ? " active" : "") + '" data-sub="2">Negocio</button>' +
      '</div>' + body + '</div>';
  }

  function bindSettings() {
    document.querySelectorAll("[data-sub]").forEach(b => b.onclick = () => { state.settingsSubTab = Number(b.getAttribute("data-sub")); render(); });
    if (state.settingsSubTab === 0) {
      document.querySelectorAll("[data-theme-set]").forEach(b => b.onclick = async () => {
        try { await api("/api/settings/appearance", { method: "PUT", json: { themeMode: b.getAttribute("data-theme-set") } }); await refreshState(true); }
        catch (err) { toast(err.message, true); }
      });
      document.querySelectorAll("[data-cur-set]").forEach(b => b.onclick = async () => {
        try { await api("/api/settings/appearance", { method: "PUT", json: { currencySymbol: b.getAttribute("data-cur-set") } }); toast("Moneda actualizada."); await refreshState(true); }
        catch (err) { toast(err.message, true); }
      });
      document.getElementById("set-backup-btn").onclick = async () => {
        try {
          const text = await api("/api/backup");
          const blob = new Blob([text], { type: "application/json" });
          const url = URL.createObjectURL(blob);
          const a = document.createElement("a");
          a.href = url; a.download = "respaldo_mercadito.json"; a.click();
          URL.revokeObjectURL(url);
          toast("Respaldo descargado.");
        } catch (err) { toast(err.message, true); }
      };
      document.getElementById("set-renew-btn").onclick = () => {
        const plans = state.data.licensePlans || [];
        openModal(
          '<h3 class="modal-title">Renovar licencia</h3>' +
          '<p class="muted">Solo el dueño de la aplicación puede renovar la licencia con la contraseña maestra.</p>' +
          '<div class="field"><label>Contraseña maestra de activación</label><input class="input" id="rn-pass" type="password"/></div>' +
          '<div class="field"><label>Nuevo plan</label><select class="select" id="rn-plan">' +
          plans.map(p => '<option value="' + esc(p.code) + '">' + esc(p.label) + '</option>').join("") + '</select></div>' +
          '<div class="modal-actions"><button class="btn btn-outline" id="rn-cancel">Cancelar</button><button class="btn btn-primary" id="rn-ok">Renovar</button></div>',
          (r) => {
            r.querySelector("#rn-cancel").onclick = closeModal;
            r.querySelector("#rn-ok").onclick = async () => {
              try {
                const res = await api("/api/license/renew", {
                  method: "POST",
                  json: { masterPassword: r.querySelector("#rn-pass").value, plan: r.querySelector("#rn-plan").value }
                });
                closeModal(); toast(res.message); await refreshState(true);
              } catch (err) { toast(err.message, true); }
            };
          }
        );
      };
    } else if (state.settingsSubTab === 1) {
      document.getElementById("usr-logout").onclick = confirmLogout;
      document.getElementById("usr-add").onclick = () => {
        openModal(
          '<h3 class="modal-title">Nuevo dependiente</h3>' +
          '<div class="field"><label>Usuario (sin espacios)</label><input class="input" id="nu-user"/></div>' +
          '<div class="field"><label>Nombre visible</label><input class="input" id="nu-name"/></div>' +
          '<div class="field"><label>Contraseña</label><input class="input" id="nu-pass" type="password"/></div>' +
          '<div class="modal-actions"><button class="btn btn-outline" id="nu-cancel">Cancelar</button><button class="btn btn-primary" id="nu-ok">Crear</button></div>',
          (r) => {
            r.querySelector("#nu-cancel").onclick = closeModal;
            r.querySelector("#nu-ok").onclick = async () => {
              try {
                const res = await api("/api/users", { method: "POST", json: { username: r.querySelector("#nu-user").value, displayName: r.querySelector("#nu-name").value, password: r.querySelector("#nu-pass").value } });
                closeModal(); toast(res.message); await refreshState(true);
              } catch (err) { toast(err.message, true); }
            };
          }
        );
      };
      document.querySelectorAll("[data-usr-edit]").forEach(b => b.onclick = () => {
        const u = (state.data.users || []).find(x => x.id === Number(b.getAttribute("data-usr-edit")));
        if (!u) return;
        openModal(
          '<h3 class="modal-title">Editar ' + esc(u.displayName) + '</h3>' +
          '<div class="field"><label>Nombre visible</label><input class="input" id="eu-name" value="' + esc(u.displayName) + '"/></div>' +
          '<div class="field"><label>Nueva contraseña (opcional)</label><input class="input" id="eu-pass" type="password"/></div>' +
          '<label class="row" style="gap:8px;margin-bottom:8px"><input type="checkbox" id="eu-active"' + (u.isActive ? " checked" : "") + '/> Perfil activo</label>' +
          '<div class="modal-actions"><button class="btn btn-outline" id="eu-cancel">Cancelar</button><button class="btn btn-primary" id="eu-ok">Guardar</button></div>',
          (r) => {
            r.querySelector("#eu-cancel").onclick = closeModal;
            r.querySelector("#eu-ok").onclick = async () => {
              try {
                const res = await api("/api/users/" + u.id, { method: "PUT", json: { displayName: r.querySelector("#eu-name").value, newPassword: r.querySelector("#eu-pass").value, isActive: r.querySelector("#eu-active").checked } });
                closeModal(); toast(res.message); await refreshState(true);
              } catch (err) { toast(err.message, true); }
            };
          }
        );
      });
      document.querySelectorAll("[data-usr-del]").forEach(b => b.onclick = async () => {
        if (!confirm("¿Eliminar este usuario?")) return;
        try { await api("/api/users/" + b.getAttribute("data-usr-del"), { method: "DELETE" }); toast("Usuario eliminado."); await refreshState(true); }
        catch (err) { toast(err.message, true); }
      });
    } else {
      document.getElementById("biz-save").onclick = async () => {
        try {
          await api("/api/business", {
            method: "PUT",
            json: {
              businessName: document.getElementById("biz-name").value,
              businessType: document.getElementById("biz-type").value,
              ownerName: document.getElementById("biz-owner").value,
              phone: document.getElementById("biz-phone").value,
              address: document.getElementById("biz-addr").value
            }
          });
          toast("Datos del negocio actualizados.");
          await refreshState(true);
        } catch (err) { toast(err.message, true); }
      };
      document.getElementById("cat-add").onclick = async () => {
        const val = document.getElementById("cat-new").value.trim();
        if (!val) return;
        try { await api("/api/categories", { method: "POST", json: { name: val } }); toast("Categoría agregada."); await refreshState(true); }
        catch (err) { toast(err.message, true); }
      };
      document.querySelectorAll("[data-cat-del]").forEach(b => b.onclick = async () => {
        try { await api("/api/categories/" + b.getAttribute("data-cat-del"), { method: "DELETE" }); toast("Categoría eliminada."); await refreshState(true); }
        catch (err) { toast(err.message, true); }
      });
      document.getElementById("unit-add").onclick = async () => {
        const val = document.getElementById("unit-new").value.trim();
        if (!val) return;
        try { await api("/api/units", { method: "POST", json: { name: val } }); toast("Unidad agregada."); await refreshState(true); }
        catch (err) { toast(err.message, true); }
      };
      document.querySelectorAll("[data-unit-del]").forEach(b => b.onclick = async () => {
        try { await api("/api/units/" + b.getAttribute("data-unit-del"), { method: "DELETE" }); toast("Unidad eliminada."); await refreshState(true); }
        catch (err) { toast(err.message, true); }
      });
    }
  }

  loadLoginInfo();
})();
