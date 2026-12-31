/* Mercadito · 100% Offline Real-Time Material 3 Web App (Exact APK Parity, no CDNs) */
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
    lastAnimatedTab: "",
    settingsSubTab: 0, // 0 Ajustes | 1 Usuarios | 2 Negocio
    loginInfo: { businessName: "Mercadito", businessType: "", themeMode: "SYSTEM", users: [] },
    loginSelectedUser: "",
    loginShowPassword: false,
    loginError: "",
    loginLoading: true,
    // POS UI state
    activePosAccountId: null,
    cart: {},
    cartDiscount: 0,
    cartNote: "",
    posCategory: "Todas",
    posSearch: "",
    posSortByPrice: false,
    payExpanded: false,
    paymentMethod: "CASH",
    splitTransfer: "",
    mobileCartOpen: false,
    // Inventory UI state
    invSearch: "",
    invCategory: "Todas",
    invLowOnly: false,
    // Reports UI state
    selectedDate: "",
    reportFilter: "ALL",
    reportSearch: "",
    serverNowOffset: 0
  };

  /* Material 3 Rounded SVG Icons matching androidx.compose.material.icons.rounded.* */
  const ICONS = {
    pos: '<svg viewBox="0 0 24 24" fill="currentColor"><path d="M19 3H5c-1.1 0-2 .9-2 2v11c0 1.1.9 2 2 2h5v2H8c-.55 0-1 .45-1 1s.45 1 1 1h8c.55 0 1-.45 1-1s-.45-1-1-1h-2v-2h5c1.1 0 2-.9 2-2V5c0-1.1-.9-2-2-2zm-1 13H6c-.55 0-1-.45-1-1V6c0-.55.45-1 1-1h12c.55 0 1 .45 1 1v9c0 .55-.45 1-1 1zM7 7h10v2H7V7zm0 4h5v2H7v-2zm7 0h3v2h-3v-2z"/></svg>',
    posOut: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.9" stroke-linecap="round" stroke-linejoin="round"><rect x="3" y="4" width="18" height="13" rx="2"/><path d="M7 8h10M7 12h4M15 12h2M8 21h8M12 17v4"/></svg>',
    home: '<svg viewBox="0 0 24 24" fill="currentColor"><path d="M11.35 3.19a1 1 0 0 1 1.3 0l8 7a1 1 0 0 1-.65 1.75H19v7a1 1 0 0 1-1 1h-4v-5a1 1 0 0 0-1-1h-2a1 1 0 0 0-1 1v5H6a1 1 0 0 1-1-1v-7H4a1 1 0 0 1-.65-1.75l8-7z"/></svg>',
    homeOut: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.9" stroke-linecap="round" stroke-linejoin="round"><path d="M3 10.5L12 3l9 7.5V20a1 1 0 0 1-1 1h-5v-6H9v6H4a1 1 0 0 1-1-1z"/></svg>',
    inventory: '<svg viewBox="0 0 24 24" fill="currentColor"><path d="M20 2H4c-1.1 0-2 .9-2 2v3.01c0 .72.43 1.34 1 1.69V20c0 1.1.9 2 2 2h14c1.1 0 2-.9 2-2V8.7c.57-.35 1-.97 1-1.69V4c0-1.1-.9-2-2-2zm-5 12H9c-.55 0-1-.45-1-1s.45-1 1-1h6c.55 0 1 .45 1 1s-.45 1-1 1zm5-7H4V4h16v3z"/></svg>',
    inventoryOut: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.9" stroke-linecap="round" stroke-linejoin="round"><rect x="3" y="3" width="18" height="4.5" rx="1"/><path d="M5 7.5V19a2 2 0 0 0 2 2h10a2 2 0 0 0 2-2V7.5M9.5 12.5h5"/></svg>',
    reports: '<svg viewBox="0 0 24 24" fill="currentColor"><path d="M19 3H5c-1.1 0-2 .9-2 2v14c0 1.1.9 2 2 2h14c1.1 0 2-.9 2-2V5c0-1.1-.9-2-2-2zM9 17H7v-5c0-.55.45-1 1-1s1 .45 1 1v5zm4 0h-2V8c0-.55.45-1 1-1s1 .45 1 1v9zm4 0h-2v-3c0-.55.45-1 1-1s1 .45 1 1v3z"/></svg>',
    reportsOut: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.9" stroke-linecap="round" stroke-linejoin="round"><rect x="3" y="3" width="18" height="18" rx="3"/><path d="M8 17v-4M12 17V7M16 17v-2"/></svg>',
    settings: '<svg viewBox="0 0 24 24" fill="currentColor"><path d="M19.43 12.98c.04-.32.07-.64.07-.98s-.03-.66-.07-.98l2.11-1.65c.19-.15.24-.42.12-.64l-2-3.46a.5.5 0 0 0-.61-.22l-2.49 1a7.03 7.03 0 0 0-1.69-.98l-.38-2.65A.49.49 0 0 0 14 2h-4c-.25 0-.46.18-.49.42l-.38 2.65c-.61.25-1.17.59-1.69.98l-2.49-1a.5.5 0 0 0-.61.22l-2 3.46c-.13.22-.07.49.12.64l2.11 1.65c-.04.32-.07.65-.07.98s.03.66.07.98l-2.11 1.65c-.19.15-.24.42-.12.64l2 3.46c.12.22.39.3.61.22l2.49-1c.52.4 1.08.73 1.69.98l.38 2.65c.03.24.24.42.49.42h4c.25 0 .46-.18.49-.42l.38-2.65c.61-.25 1.17-.59 1.69-.98l2.49 1c.23.09.49 0 .61-.22l2-3.46c.12-.22.07-.49-.12-.64l-2.11-1.65zM12 15.5a3.5 3.5 0 1 1 0-7 3.5 3.5 0 0 1 0 7z"/></svg>',
    settingsOut: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.9" stroke-linecap="round" stroke-linejoin="round"><circle cx="12" cy="12" r="3"/><path d="M19.4 15a1.65 1.65 0 0 0 .33 1.82l.06.06a2 2 0 1 1-2.83 2.83l-.06-.06a1.65 1.65 0 0 0-1.82-.33 1.65 1.65 0 0 0-1 1.51V21a2 2 0 1 1-4 0v-.09a1.65 1.65 0 0 0-1-1.51 1.65 1.65 0 0 0-1.82.33l-.06.06a2 2 0 1 1-2.83-2.83l.06-.06a1.65 1.65 0 0 0 .33-1.82 1.65 1.65 0 0 0-1.51-1H3a2 2 0 1 1 0-4h.09a1.65 1.65 0 0 0 1.51-1 1.65 1.65 0 0 0-.33-1.82l-.06-.06a2 2 0 1 1 2.83-2.83l.06.06a1.65 1.65 0 0 0 1.82.33h.09a1.65 1.65 0 0 0 1-1.51V3a2 2 0 1 1 4 0v.09a1.65 1.65 0 0 0 1 1.51 1.65 1.65 0 0 0 1.82-.33l.06-.06a2 2 0 1 1 2.83 2.83l-.06.06a1.65 1.65 0 0 0-.33 1.82v.09a1.65 1.65 0 0 0 1.51 1H21a2 2 0 1 1 0 4h-.09a1.65 1.65 0 0 0-1.51 1z"/></svg>',
    plus: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.4" stroke-linecap="round"><path d="M12 5v14M5 12h14"/></svg>',
    minus: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.4" stroke-linecap="round"><path d="M5 12h14"/></svg>',
    close: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round"><path d="M6 6l12 12M18 6L6 18"/></svg>',
    check: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.6" stroke-linecap="round" stroke-linejoin="round"><path d="M5 13l4 4L19 7"/></svg>',
    search: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round"><circle cx="11" cy="11" r="7"/><path d="M20 20l-3.8-3.8"/></svg>',
    logout: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.1" stroke-linecap="round" stroke-linejoin="round"><path d="M9 21H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h4M16 17l5-5-5-5M21 12H9"/></svg>',
    lockOpen: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.1" stroke-linecap="round" stroke-linejoin="round"><rect x="4" y="11" width="16" height="10" rx="2"/><path d="M8 11V7a4 4 0 0 1 7.6-1.7"/></svg>',
    closure: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.1" stroke-linecap="round" stroke-linejoin="round"><rect x="5" y="3" width="14" height="18" rx="2"/><path d="M9 12l2 2 4-4M9 7h6"/></svg>',
    print: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.1" stroke-linecap="round" stroke-linejoin="round"><path d="M6 9V3h12v6M6 18H4a2 2 0 0 1-2-2v-5a2 2 0 0 1 2-2h16a2 2 0 0 1 2 2v5a2 2 0 0 1-2 2h-2"/><rect x="6" y="14" width="12" height="7" rx="1"/></svg>',
    chevDown: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.3" stroke-linecap="round" stroke-linejoin="round"><path d="M6 9l6 6 6-6"/></svg>',
    chevLeft: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.3" stroke-linecap="round" stroke-linejoin="round"><path d="M15 6l-6 6 6 6"/></svg>',
    chevRight: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.3" stroke-linecap="round" stroke-linejoin="round"><path d="M9 6l6 6-6 6"/></svg>',
    cash: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><rect x="2" y="6" width="20" height="12" rx="2"/><circle cx="12" cy="12" r="2.8"/><path d="M6 12h.01M18 12h.01"/></svg>',
    bank: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M3 10l9-6 9 6H3zM5 10v8M9.5 10v8M14.5 10v8M19 10v8M3 20h18"/></svg>',
    trend: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round"><path d="M3 17l6-6 4 4 8-8"/><path d="M14 7h7v7"/></svg>',
    warn: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.1" stroke-linecap="round" stroke-linejoin="round"><path d="M10.3 3.9L1.8 18a2 2 0 0 0 1.7 3h17a2 2 0 0 0 1.7-3L13.7 3.9a2 2 0 0 0-3.4 0zM12 9v4M12 17h.01"/></svg>',
    edit: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M12 20h9M16.5 3.5a2.1 2.1 0 0 1 3 3L7 19l-4 1 1-4L16.5 3.5z"/></svg>',
    trash: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M3 6h18M8 6V4h8v2M19 6l-1 14H6L5 6"/></svg>',
    undo: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.1" stroke-linecap="round" stroke-linejoin="round"><path d="M9 14L4 9l5-5"/><path d="M4 9h10.5a5.5 5.5 0 0 1 0 11H11"/></svg>',
    admin: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M12 2l7 3v6c0 5-3.5 9-7 11-3.5-2-7-6-7-11V5l7-3z"/><circle cx="12" cy="10" r="2.2"/><path d="M8.5 16c.8-1.4 2-2 3.5-2s2.7.6 3.5 2"/></svg>',
    camera: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M23 19a2 2 0 0 1-2 2H3a2 2 0 0 1-2-2V8a2 2 0 0 1 2-2h4l2-3h6l2 3h4a2 2 0 0 1 2 2z"/><circle cx="12" cy="13" r="4"/></svg>',
    eye: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M1 12s4-7 11-7 11 7 11 7-4 7-11 7-11-7-11-7z"/><circle cx="12" cy="12" r="3"/></svg>',
    eyeOff: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M17.9 17.9A10.9 10.9 0 0 1 12 19c-7 0-11-7-11-7a18.5 18.5 0 0 1 5.1-5.9M9.9 4.2A9.1 9.1 0 0 1 12 5c7 0 11 7 11 7a18.5 18.5 0 0 1-2.2 3.2M1 1l22 22"/></svg>',
    login: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round"><path d="M15 3h4a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2h-4M10 17l5-5-5-5M15 12H3"/></svg>',
    backup: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4M7 10l5 5 5-5M12 15V3"/></svg>',
    shield: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M12 2l7 3v6c0 5-3.5 9-7 11-3.5-2-7-6-7-11V5l7-3z"/><path d="M9 12l2 2 4-4"/></svg>',
    sun: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round"><circle cx="12" cy="12" r="4"/><path d="M12 2v2M12 20v2M4.9 4.9l1.4 1.4M17.7 17.7l1.4 1.4M2 12h2M20 12h2M4.9 19.1l1.4-1.4M17.7 6.3l1.4-1.4"/></svg>',
    moon: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M21 12.8A9 9 0 1 1 11.2 3a7 7 0 0 0 9.8 9.8z"/></svg>',
    auto: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round"><circle cx="12" cy="12" r="9"/><path d="M12 3a9 9 0 0 1 0 18V3z" fill="currentColor" opacity="0.3"/></svg>',
    store: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M3 9l1.5-5h15L21 9M4 9v10a1 1 0 0 0 1 1h14a1 1 0 0 0 1-1V9M9 20v-6h6v6"/></svg>',
    users: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M17 21v-2a4 4 0 0 0-4-4H5a4 4 0 0 0-4 4v2"/><circle cx="9" cy="7" r="4"/><path d="M23 21v-2a4 4 0 0 0-3-3.9M16 3.1a4 4 0 0 1 0 7.8"/></svg>',
    cart: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.1" stroke-linecap="round" stroke-linejoin="round"><circle cx="9" cy="20" r="1.5"/><circle cx="18" cy="20" r="1.5"/><path d="M2 3h3l2.4 11.2a2 2 0 0 0 2 1.6h8.7a2 2 0 0 0 2-1.5L22 7H6"/></svg>',
    sort: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.1" stroke-linecap="round"><path d="M3 7h12M3 12h8M3 17h4M18 5v14M15 16l3 3 3-3"/></svg>',
    wifi: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.1" stroke-linecap="round"><path d="M5 12.6a10 10 0 0 1 14 0M8.5 16a5 5 0 0 1 7 0M2 9a15 15 0 0 1 20 0"/><circle cx="12" cy="19.2" r="1" fill="currentColor"/></svg>',
    code: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.1" stroke-linecap="round" stroke-linejoin="round"><polyline points="16 18 22 12 16 6"/><polyline points="8 6 2 12 8 18"/></svg>',
    person: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.1" stroke-linecap="round" stroke-linejoin="round"><circle cx="12" cy="8" r="4"/><path d="M4 20c0-4 3.6-7 8-7s8 3 8 7"/></svg>',
    restaurant: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.1" stroke-linecap="round" stroke-linejoin="round"><path d="M3 2v7c0 1.7 1.3 3 3 3s3-1.3 3-3V2M6 2v20M21 15V2a5 5 0 0 0-5 5v6c0 1.1.9 2 2 2h3v7"/></svg>',
    receipt: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.1" stroke-linecap="round" stroke-linejoin="round"><path d="M4 2v20l3-2 3 2 2-2 2 2 3-2 3 2V2l-3 2-3-2-2 2-2-2-3 2-3-2z"/><path d="M8 9h8M8 13h8M8 17h5"/></svg>'
  };

  /* Category icon colors matching FormatUtils.categoryVisual() */
  function categoryColor(cat) {
    switch (cat) {
      case "Frutas": return "#1E4E8C";
      case "Verduras": return "#0B6E75";
      case "Lácteos": return "#2B6CB0";
      case "Abarrotes": return "#0F2C59";
      case "Carnes": return "#9F3128";
      case "Panadería": return "#3E608C";
      case "Bebidas": return "#0E7490";
      case "Limpieza": return "#3B5998";
      case "Otros": return "#52647D";
      default: return "#0F2C59";
    }
  }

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

  function pad2(n) {
    const s = String(n);
    return s.length < 2 ? "0" + s : s;
  }

  function closestEl(el, selector) {
    if (!el) return null;
    if (el.closest) return el.closest(selector);
    let node = el;
    const matchFn = node.matches || node.msMatchesSelector || node.webkitMatchesSelector;
    while (node && node.nodeType === 1) {
      if (matchFn && matchFn.call(node, selector)) return node;
      node = node.parentElement || node.parentNode;
    }
    return null;
  }

  function fmtTime(ts) {
    if (!ts) return "—";
    const d = new Date(ts);
    return pad2(d.getHours()) + ":" + pad2(d.getMinutes());
  }

  function fmtDateTime(ts) {
    if (!ts) return "—";
    const d = new Date(ts);
    return pad2(d.getDate()) + "/" + pad2(d.getMonth() + 1) + "/" + d.getFullYear() + " " + fmtTime(ts);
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
    if (h > 0) return h + "h " + m + "m " + pad2(sec) + "s";
    if (m > 0) return m + "m " + pad2(sec) + "s";
    return sec + "s";
  }

  function shiftDate(key, delta) {
    const parts = String(key || "").split("-");
    const d = parts.length === 3 ? new Date(Number(parts[0]), Number(parts[1]) - 1, Number(parts[2])) : new Date();
    d.setDate(d.getDate() + delta);
    return d.getFullYear() + "-" + pad2(d.getMonth() + 1) + "-" + pad2(d.getDate());
  }

  function applyTheme(mode) {
    let dark = false;
    if (mode === "DARK") dark = true;
    else if (mode === "SYSTEM") dark = window.matchMedia && window.matchMedia("(prefers-color-scheme: dark)").matches;
    document.documentElement.setAttribute("data-theme", dark ? "dark" : "light");
    const themeMeta = document.querySelectorAll('meta[name="theme-color"]');
    themeMeta.forEach(m => m.setAttribute("content", dark ? "#091322" : "#0F2C59"));
  }

  /* Global safety net so older browsers never get stuck on a blank screen */
  window.addEventListener("error", (ev) => {
    const appEl = document.getElementById("app");
    if (appEl && !appEl.children.length) {
      appEl.innerHTML = '<div class="login-shell"><div class="login-card" style="text-align:center">' +
        '<h2 class="login-title">No se pudo cargar Mercadito</h2>' +
        '<p class="login-sub">' + esc((ev && ev.message) || "Error de compatibilidad en el navegador.") + '</p>' +
        '<button type="button" class="btn btn-primary btn-block" onclick="location.reload()">Reintentar</button>' +
        '</div></div>';
    }
  });

  /* Material ripple feedback (PointerEvent with touch/mouse fallback for older Safari/WebViews) */
  function spawnRipple(e) {
    const target = closestEl(e.target, ".btn, .prod-tile, .pos-cat-btn, .qa-tile, .chip, .rail-btn, .fab-extended, .seg-btn, .user-chip, .pos-mobile-bar");
    if (!target || target.disabled) return;
    target.classList.add("ripple-host");
    const rect = target.getBoundingClientRect();
    const size = Math.max(rect.width, rect.height);
    const point = (e.touches && e.touches[0]) ? e.touches[0] : e;
    const rip = document.createElement("span");
    rip.className = "m3-ripple";
    rip.style.width = rip.style.height = size + "px";
    rip.style.left = ((point.clientX || rect.left) - rect.left - size / 2) + "px";
    rip.style.top = ((point.clientY || rect.top) - rect.top - size / 2) + "px";
    target.appendChild(rip);
    setTimeout(() => { if (rip.parentNode) rip.parentNode.removeChild(rip); }, 540);
  }
  if (window.PointerEvent) {
    document.addEventListener("pointerdown", spawnRipple);
  } else {
    document.addEventListener("touchstart", spawnRipple, { passive: true });
    document.addEventListener("mousedown", spawnRipple);
  }

  /* Keyboard shortcuts for Windows, macOS, ChromeOS */
  document.addEventListener("keydown", (e) => {
    if (e.key === "Escape") {
      if (document.getElementById("modal-root").children.length > 0) closeModal();
      else if (state.mobileCartOpen) { state.mobileCartOpen = false; closeModal(); }
    }
    if ((e.ctrlKey || e.metaKey) && e.key.toLowerCase() === "k") {
      const searchEl = document.getElementById("pos-search") || document.getElementById("inv-search");
      if (searchEl) { e.preventDefault(); searchEl.focus(); searchEl.select(); }
    }
  });

  function toast(msg, isError) {
    const root = document.getElementById("toast-root");
    const el = document.createElement("div");
    el.className = "toast" + (isError ? " error" : "");
    el.textContent = msg;
    root.appendChild(el);
    setTimeout(() => {
      el.classList.add("leaving");
      setTimeout(() => el.remove(), 220);
    }, 3100);
  }

  function xhrRequest(path, opts, timeoutMs) {
    return new Promise((resolve, reject) => {
      const xhr = new XMLHttpRequest();
      xhr.open(opts.method || "GET", path, true);
      xhr.timeout = timeoutMs;
      Object.keys(opts.headers || {}).forEach(k => xhr.setRequestHeader(k, opts.headers[k]));
      xhr.onload = () => {
        const ct = xhr.getResponseHeader("Content-Type") || "";
        resolve({
          status: xhr.status,
          ok: xhr.status >= 200 && xhr.status < 300,
          contentType: ct,
          text: () => Promise.resolve(xhr.responseText || ""),
          json: () => {
            try { return Promise.resolve(JSON.parse(xhr.responseText || "{}")); }
            catch (e) { return Promise.reject(e); }
          }
        });
      };
      xhr.onerror = () => reject(new Error("Sin respuesta del teléfono"));
      xhr.ontimeout = () => reject(new Error("Tiempo de espera agotado"));
      xhr.send(opts.body !== undefined ? opts.body : null);
    });
  }

  async function api(path, options) {
    const opts = Object.assign({ method: "GET", headers: {} }, options || {});
    if (state.token) opts.headers["Authorization"] = "Bearer " + state.token;
    if (opts.json !== undefined) {
      opts.headers["Content-Type"] = "application/json";
      opts.body = JSON.stringify(opts.json);
      delete opts.json;
    }
    const timeoutMs = opts.timeoutMs || 10000;
    delete opts.timeoutMs;
    let res;
    if (typeof window.fetch === "function") {
      let timerId = null;
      let controller = null;
      if (typeof window.AbortController === "function") {
        controller = new AbortController();
        opts.signal = controller.signal;
        timerId = setTimeout(() => { try { controller.abort(); } catch (_e) {} }, timeoutMs);
      }
      try {
        const fetchPromise = fetch(path, Object.assign({ cache: "no-store", credentials: "same-origin" }, opts));
        const rawRes = controller ? await fetchPromise : await Promise.race([
          fetchPromise,
          new Promise((_, rej) => { timerId = setTimeout(() => rej(new Error("Tiempo de espera agotado")), timeoutMs); })
        ]);
        res = {
          status: rawRes.status,
          ok: rawRes.ok,
          contentType: rawRes.headers.get("Content-Type") || "",
          text: () => rawRes.text(),
          json: () => rawRes.json()
        };
      } catch (err) {
        if (err && err.name === "AbortError") throw new Error("Tiempo de espera agotado");
        throw err;
      } finally {
        if (timerId) clearTimeout(timerId);
      }
    } else {
      res = await xhrRequest(path, opts, timeoutMs);
    }
    if (res.status === 401 && path !== "/api/login") {
      forceLogout("Tu sesión expiró. Vuelve a iniciar sesión.");
      throw new Error("Sesión expirada");
    }
    const ct = res.contentType || "";
    if (!res.ok) {
      let msg = "Error en la operación";
      if (ct.indexOf("application/json") >= 0) {
        const err = await res.json().catch(() => ({}));
        if (err.error) msg = err.error;
      }
      throw new Error(msg);
    }
    if (ct.indexOf("application/json") >= 0) return await res.json();
    return await res.text();
  }

  function isAdmin() { return !!(state.user && state.user.role === "ADMIN"); }
  function cartCount() { return Object.keys(state.cart).length; }

  function forceLogout(msg) {
    stopPolling();
    state.token = null;
    state.user = null;
    state.data = null;
    state.version = -1;
    state.activePosAccountId = null;
    state.cart = {};
    state.cartDiscount = 0;
    state.cartNote = "";
    state.activeTab = "pos";
    state.lastAnimatedTab = "";
    state.mobileCartOpen = false;
    closeModal();
    if (msg) toast(msg, true);
    loadLoginInfo();
  }

  async function loadLoginInfo() {
    state.loginLoading = true;
    try {
      const info = await api("/api/login-users", { timeoutMs: 8000 });
      state.loginInfo = info;
      applyTheme(info.themeMode || "SYSTEM");
      document.title = (info.businessName || "Mercadito") + " · Web Local";
      if (!state.loginSelectedUser && info.users && info.users.length) {
        state.loginSelectedUser = info.users[0].username;
      }
      state.online = true;
    } catch (_e) {
      state.online = false;
    } finally {
      state.loginLoading = false;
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
        document.title = res.settings.businessName + " · Mercadito";
        // Sync active POS account with server updates
        const accounts = res.posAccounts || [];
        if (state.activePosAccountId) {
          const matched = accounts.find(a => a.id === state.activePosAccountId);
          const allowed = matched && (
            (matched.kind === "CLIENT" && res.settings.storeModeEnabled) ||
            (matched.kind === "TABLE" && res.settings.restaurantModeEnabled)
          );
          if (!allowed) {
            state.activePosAccountId = null;
            clearLocalCartFields();
          } else {
            applyAccountToCartFields(matched);
          }
        }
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
      if (document.getElementById("modal-root").children.length > 0) return;
      const active = document.activeElement;
      if (active && (active.tagName === "INPUT" || active.tagName === "TEXTAREA" || active.tagName === "SELECT")) return;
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
    root.innerHTML = '<div class="modal-backdrop" id="modal-backdrop"><div class="modal-card"><div class="sheet-handle"></div>' + html + '</div></div>';
    root.querySelector("#modal-backdrop").addEventListener("click", (e) => {
      if (e.target.id === "modal-backdrop") closeModal();
    });
    if (typeof onBind === "function") onBind(root);
  }

  function closeModal() {
    document.getElementById("modal-root").innerHTML = "";
    state.mobileCartOpen = false;
  }

  function confirmLogout() {
    if (cartCount() > 0) {
      openModal(
        '<h3 class="modal-title">' + ICONS.logout + ' ¿Salir del perfil?</h3>' +
        '<p class="muted">Tienes productos en el ticket sin cobrar. Si sales ahora se vaciará el ticket.</p>' +
        '<div class="modal-actions">' +
        '<button class="btn btn-outline" id="dlg-cancel">Cancelar</button>' +
        '<button class="btn btn-danger-solid" id="dlg-confirm">Salir</button></div>',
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

  /* ===================== RENDER SHELL ===================== */
  function render() {
    const app = document.getElementById("app");
    if (!state.token || !state.data) {
      app.innerHTML = renderLogin();
      bindLogin();
      return;
    }
    const admin = isAdmin();
    if (!admin) state.activeTab = "pos";

    const shouldAnim = state.lastAnimatedTab !== state.activeTab;
    state.lastAnimatedTab = state.activeTab;

    let content = "";
    switch (state.activeTab) {
      case "home": content = renderHome(); break;
      case "inventory": content = renderInventory(); break;
      case "reports": content = renderReports(); break;
      case "settings": content = renderSettings(); break;
      default: content = renderPos(); break;
    }

    const tabs = admin ? [
      { id: "pos", label: "Caja", on: ICONS.pos, off: ICONS.posOut },
      { id: "home", label: "Inicio", on: ICONS.home, off: ICONS.homeOut },
      { id: "inventory", label: "Inventario", on: ICONS.inventory, off: ICONS.inventoryOut },
      { id: "reports", label: "Reportes", on: ICONS.reports, off: ICONS.reportsOut },
      { id: "settings", label: "Ajustes", on: ICONS.settings, off: ICONS.settingsOut }
    ] : [];

    const railHtml = admin ? (
      '<nav class="nav-rail" aria-label="Navegación principal">' +
      '<div class="rail-brand" title="Mercadito"><img src="/icon-192.png" alt="Mercadito"/></div>' +
      tabs.map(t => {
        const active = state.activeTab === t.id;
        return '<button class="rail-btn' + (active ? " active" : "") + '" data-tab="' + t.id + '" title="' + t.label + '">' +
          '<span class="rail-pill-indicator">' + (active ? t.on : t.off) + '</span>' +
          '<span>' + t.label + '</span></button>';
      }).join("") +
      '<div class="rail-spacer"></div>' +
      '<span class="live-dot' + (state.online ? "" : " offline") + '" title="Sincronización en tiempo real"></span>' +
      '</nav>'
    ) : "";

    const bottomNavHtml = admin ? (
      '<nav class="bottom-nav" aria-label="Navegación inferior"><div class="bottom-nav-inner">' +
      tabs.map(t => {
        const active = state.activeTab === t.id;
        return '<button class="rail-btn' + (active ? " active" : "") + '" data-tab="' + t.id + '">' +
          '<span class="rail-pill-indicator">' + (active ? t.on : t.off) + '</span>' +
          '<span>' + t.label + '</span></button>';
      }).join("") +
      '</div></nav>'
    ) : "";

    const fabHtml = (admin && (state.activeTab === "home" || state.activeTab === "inventory")) ? (
      '<button type="button" class="fab-extended" id="global-fab-add">' + ICONS.plus + '<span>Nuevo producto</span></button>'
    ) : "";

    app.innerHTML = '<div class="app-shell">' + railHtml +
      '<main class="main-area' + (shouldAnim ? " anim-tab" : "") + '">' + content + '</main></div>' +
      bottomNavHtml + fabHtml;

    app.querySelectorAll("[data-tab]").forEach(btn => {
      btn.onclick = () => {
        const next = btn.getAttribute("data-tab");
        if (next === state.activeTab) return;
        state.activeTab = next;
        render();
      };
    });
    const fab = document.getElementById("global-fab-add");
    if (fab) fab.onclick = () => openProductModal(null);

    if (state.activeTab === "pos") bindPos();
    else if (state.activeTab === "home") bindHome();
    else if (state.activeTab === "inventory") bindInventory();
    else if (state.activeTab === "reports") bindReports();
    else if (state.activeTab === "settings") bindSettings();
  }

  /* ===================== LOGIN SCREEN ===================== */
  function renderLogin() {
    const users = state.loginInfo.users || [];
    return '<div class="login-shell"><div class="login-card">' +
      '<div class="login-brand-center">' +
      '<img src="/icon-192.png" alt="Mercadito" class="app-icon-img"/>' +
      '<h1 class="login-title">' + esc(state.loginInfo.businessName || "Mercadito") + '</h1>' +
      '<p class="login-sub">Selecciona tu perfil e ingresa tu contraseña</p>' +
      '</div>' +
      (users.length ? (
        '<div class="login-profiles-label">Perfiles activos</div>' +
        '<div class="user-flow">' +
        users.map(u =>
          '<button type="button" class="user-chip' + (state.loginSelectedUser === u.username ? " selected" : "") + '" data-pick-user="' + esc(u.username) + '">' +
          (u.role === "ADMIN" ? ICONS.admin : ICONS.posOut) +
          '<span>' + esc(u.displayName) + '</span></button>'
        ).join("") + '</div>'
      ) : '') +
      '<form id="login-form">' +
      '<div class="field"><label>Usuario</label>' +
      '<input class="input" id="login-username" value="' + esc(state.loginSelectedUser) + '" placeholder="Tu usuario" autocomplete="username" autocapitalize="none" required /></div>' +
      '<div class="field"><label>Contraseña</label>' +
      '<div class="pw-wrap"><input class="input" id="login-password" type="' + (state.loginShowPassword ? "text" : "password") + '" placeholder="••••" autocomplete="current-password" required />' +
      '<button type="button" class="pw-eye" id="login-eye" aria-label="Mostrar contraseña">' + (state.loginShowPassword ? ICONS.eyeOff : ICONS.eye) + '</button></div></div>' +
      (state.loginError ? '<p style="color:var(--error);font-size:13px;font-weight:700;margin:2px 0 10px">' + esc(state.loginError) + '</p>' : '') +
      '<button type="submit" class="btn btn-primary btn-block">' + ICONS.login + '<span>Entrar a Mercadito</span></button>' +
      '</form>' +
      '<div style="margin-top:14px;display:flex;flex-direction:column;align-items:center;gap:8px">' +
      '<span class="live-pill' + (state.online ? "" : " offline") + '">' +
      '<span class="live-dot' + (state.online ? "" : " offline") + '"></span>' +
      (state.loginLoading ? "Conectando con Mercadito…" : (state.online ? "Conectado por WiFi local" : "Sin conexión con el teléfono")) +
      '</span>' +
      (!state.online && !state.loginLoading ? (
        '<button type="button" class="btn btn-outline btn-sm" id="login-retry-btn">Reintentar conexión</button>' +
        '<p class="tiny" style="text-align:center;margin:0">Verifica que este dispositivo esté en el mismo WiFi o Hotspot del teléfono y que la dirección empiece por <strong>http://</strong>.</p>'
      ) : '') +
      '</div></div></div>';
  }

  function bindLogin() {
    const retryBtn = document.getElementById("login-retry-btn");
    if (retryBtn) retryBtn.onclick = () => { loadLoginInfo(); };
    document.querySelectorAll("[data-pick-user]").forEach(btn => {
      btn.onclick = () => {
        state.loginSelectedUser = btn.getAttribute("data-pick-user");
        document.getElementById("login-username").value = state.loginSelectedUser;
        document.querySelectorAll("[data-pick-user]").forEach(b => b.classList.toggle("selected", b === btn));
        document.getElementById("login-password").focus();
      };
    });
    document.getElementById("login-eye").onclick = () => {
      state.loginShowPassword = !state.loginShowPassword;
      const pw = document.getElementById("login-password");
      pw.type = state.loginShowPassword ? "text" : "password";
      document.getElementById("login-eye").innerHTML = state.loginShowPassword ? ICONS.eyeOff : ICONS.eye;
    };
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
        state.lastAnimatedTab = "";
        await refreshState(true);
        startPolling();
      } catch (err) {
        state.loginError = err.message || "Credenciales incorrectas";
        render();
      }
    };
  }

  /* ===================== POS (CAJA) & MULTI-CUENTA ===================== */
  function isMultiAccountEnabled() {
    const s = state.data && state.data.settings;
    return !!(s && (s.storeModeEnabled || s.restaurantModeEnabled));
  }

  function getVisiblePosAccounts() {
    const s = state.data && state.data.settings;
    if (!s) return [];
    return (state.data.posAccounts || []).filter(a =>
      (a.kind === "CLIENT" && s.storeModeEnabled) ||
      (a.kind === "TABLE" && s.restaurantModeEnabled)
    );
  }

  function getActivePosAccount() {
    if (!state.activePosAccountId || !isMultiAccountEnabled()) return null;
    return getVisiblePosAccounts().find(a => a.id === state.activePosAccountId) || null;
  }

  function clearLocalCartFields() {
    state.cart = {};
    state.cartDiscount = 0;
    state.cartNote = "";
    state.paymentMethod = "CASH";
    state.splitTransfer = "";
    state.payExpanded = false;
  }

  function applyAccountToCartFields(acc) {
    const nextCart = {};
    (acc.items || []).forEach(it => {
      if (it.productId > 0 && it.quantity > 0) nextCart[it.productId] = it.quantity;
    });
    state.cart = nextCart;
    state.cartDiscount = Number(acc.discount || 0);
    state.cartNote = String(acc.note || "");
    state.paymentMethod = acc.paymentMethod || "CASH";
    state.splitTransfer = String(acc.splitTransferInput || "");
  }

  function syncActiveAccountToServer() {
    const id = state.activePosAccountId;
    if (!id) return;
    const items = Object.keys(state.cart).map(pid => ({ productId: Number(pid), quantity: state.cart[pid] }));
    const payload = {
      items,
      note: state.cartNote,
      paymentMethod: state.paymentMethod,
      splitTransferInput: state.splitTransfer
    };
    if (isAdmin()) payload.discount = Number(state.cartDiscount || 0);
    api("/api/pos-accounts/" + encodeURIComponent(id), { method: "PUT", json: payload }).catch(() => {});
  }

  async function selectPosAccount(id) {
    if (!id) {
      state.activePosAccountId = null;
      clearLocalCartFields();
      if (state.mobileCartOpen) openMobileCartSheet(); else render();
      return;
    }
    const acc = getVisiblePosAccounts().find(a => a.id === id);
    if (!acc) return;
    state.activePosAccountId = acc.id;
    applyAccountToCartFields(acc);
    if (state.mobileCartOpen) openMobileCartSheet(); else render();
  }

  async function createPosAccount(kind) {
    try {
      const res = await api("/api/pos-accounts", { method: "POST", json: { kind } });
      if (state.data && Array.isArray(res.posAccounts)) state.data.posAccounts = res.posAccounts;
      state.activePosAccountId = res.accountId;
      clearLocalCartFields();
      toast(res.message || "Cuenta abierta.");
      if (state.mobileCartOpen) openMobileCartSheet(); else render();
      refreshState(false);
    } catch (err) {
      toast(err.message, true);
    }
  }

  function confirmDeletePosAccount(acc) {
    if (!acc) return;
    openModal(
      '<h3 class="modal-title">' + ICONS.trash + ' ¿Eliminar / cancelar ' + esc(acc.name) + '?</h3>' +
      '<p class="muted">Se eliminará esta cuenta (' + (acc.itemCount || 0) + ' producto(s), ' + fmtMoney(acc.total || 0) + ') sin descontar existencias del inventario.</p>' +
      '<div class="modal-actions">' +
      '<button type="button" class="btn btn-outline" id="del-acc-cancel">Seguir vendiendo</button>' +
      '<button type="button" class="btn btn-danger-solid" id="del-acc-ok">Eliminar cuenta</button></div>',
      (r) => {
        r.querySelector("#del-acc-cancel").onclick = closeModal;
        r.querySelector("#del-acc-ok").onclick = async () => {
          try {
            const res = await api("/api/pos-accounts/" + encodeURIComponent(acc.id), { method: "DELETE" });
            if (state.activePosAccountId === acc.id) {
              state.activePosAccountId = null;
              clearLocalCartFields();
            }
            closeModal();
            toast(res.message || "Cuenta eliminada.");
            await refreshState(true);
          } catch (err) {
            toast(err.message, true);
          }
        };
      }
    );
  }

  function openPosAccountDetailModal(acc) {
    if (!acc) return;
    const isOpen = !!(state.data && state.data.activeCashSession);
    const items = acc.items || [];
    const linesHtml = items.length === 0
      ? '<p class="muted" style="text-align:center;padding:12px 0">Esta cuenta todavía no tiene productos cargados.</p>'
      : '<div class="stack" style="gap:6px;max-height:260px;overflow-y:auto">' +
        items.map(it =>
          '<div class="list-item"><div><strong>' + esc(it.name) + '</strong>' +
          '<div class="tiny tabular">' + fmtQty(it.quantity) + ' ' + esc(it.unit) + ' × ' + fmtMoney(it.salePrice) + '</div></div>' +
          '<strong class="tabular" style="color:var(--primary)">' + fmtMoney(it.lineTotal) + '</strong></div>'
        ).join("") + '</div>';
    openModal(
      '<h3 class="modal-title">' + (acc.kind === "TABLE" ? ICONS.restaurant : ICONS.person) + ' Cuenta · ' + esc(acc.name) + '</h3>' +
      '<div class="list-item" style="margin-bottom:10px"><div><div class="tiny">' + (acc.kind === "TABLE" ? "Mesa" : "Cliente") + '</div>' +
      '<strong style="font-size:13px">Abierta: ' + fmtTime(acc.createdAt) + '</strong></div>' +
      '<span class="badge primary">' + items.length + ' prod.</span></div>' +
      linesHtml +
      (acc.note ? '<p class="tiny" style="margin:8px 0">Nota: ' + esc(acc.note) + '</p>' : '') +
      '<div style="border-top:1px solid var(--border);margin:10px 0;padding-top:10px">' +
      '<div class="row-between"><span class="muted">Subtotal</span><span class="tabular">' + fmtMoney(acc.subtotal || 0) + '</span></div>' +
      ((acc.discount || 0) > 0.004 ? '<div class="row-between" style="color:var(--error)"><span>Descuento</span><span class="tabular">-' + fmtMoney(acc.discount) + '</span></div>' : '') +
      '<div class="row-between" style="margin-top:6px"><strong>Total de la cuenta</strong><strong class="tabular" style="font-size:18px;color:var(--primary)">' + fmtMoney(acc.total || 0) + '</strong></div></div>' +
      '<button type="button" class="btn btn-danger btn-block" id="acc-det-del" style="margin-bottom:10px">' + ICONS.trash + '<span>Eliminar / Cancelar ' + (acc.kind === "TABLE" ? "mesa" : "cliente") + '</span></button>' +
      '<div class="modal-actions">' +
      '<button type="button" class="btn btn-outline" id="acc-det-close">Cerrar</button>' +
      '<button type="button" class="btn btn-primary" id="acc-det-pay"' + (isOpen && items.length > 0 ? "" : " disabled") + '>' + ICONS.check + '<span>Cobrar</span></button></div>',
      (r) => {
        r.querySelector("#acc-det-close").onclick = closeModal;
        r.querySelector("#acc-det-del").onclick = () => confirmDeletePosAccount(acc);
        r.querySelector("#acc-det-pay").onclick = async () => {
          state.activePosAccountId = acc.id;
          applyAccountToCartFields(acc);
          closeModal();
          await executeCheckout();
        };
      }
    );
  }

  function renderPosAccountsStrip(inCatalog) {
    if (!isMultiAccountEnabled()) return "";
    const s = state.data.settings;
    const accounts = getVisiblePosAccounts();
    return '<div class="pos-accounts-strip' + (inCatalog ? " in-catalog" : "") + '">' +
      '<button type="button" class="pos-acc-chip' + (!state.activePosAccountId ? " active" : "") + '" data-sel-acc="">' +
      ICONS.receipt + '<span>Ticket</span></button>' +
      accounts.map(a =>
        '<button type="button" class="pos-acc-chip' + (state.activePosAccountId === a.id ? " active" : "") + '" data-sel-acc="' + esc(a.id) + '">' +
        (a.kind === "TABLE" ? ICONS.restaurant : ICONS.person) +
        '<span>' + esc(a.name) + '</span>' +
        ((a.items || []).length > 0 ? '<span class="pos-acc-amt">' + fmtMoney(a.total || 0) + '</span>' : '') +
        '</button>'
      ).join("") +
      (s.storeModeEnabled ? '<button type="button" class="pos-acc-chip add-btn" data-add-acc="CLIENT">' + ICONS.plus + '<span>Cliente</span></button>' : '') +
      (s.restaurantModeEnabled ? '<button type="button" class="pos-acc-chip add-btn" data-add-acc="TABLE">' + ICONS.plus + '<span>Mesa</span></button>' : '') +
      '</div>';
  }

  function bindPosAccountStrip(container) {
    container.querySelectorAll("[data-sel-acc]").forEach(b => {
      b.onclick = () => selectPosAccount(b.getAttribute("data-sel-acc") || null);
    });
    container.querySelectorAll("[data-add-acc]").forEach(b => {
      b.onclick = () => createPosAccount(b.getAttribute("data-add-acc"));
    });
  }

  function computeCartTotals() {
    const byId = {};
    (state.data.products || []).forEach(p => { byId[p.id] = p; });
    const lines = [];
    let subtotal = 0;
    let totalUnits = 0;
    Object.keys(state.cart).forEach(pid => {
      const p = byId[pid];
      const qty = state.cart[pid];
      if (!p || qty <= 0) return;
      const lineTotal = p.salePrice * qty;
      subtotal += lineTotal;
      totalUnits += qty;
      lines.push({ product: p, qty, lineTotal });
    });
    const discount = isAdmin() ? Math.min(Math.max(0, Number(state.cartDiscount || 0)), subtotal) : 0;
    const total = Math.max(0, subtotal - discount);
    return { lines, subtotal, discount, total, totalUnits };
  }

  function renderCartControlsInner(forSheet) {
    const d = state.data;
    const isOpen = !!d.activeCashSession;
    const admin = isAdmin();
    const { lines, subtotal, discount, total } = computeCartTotals();
    const methodLabel = state.paymentMethod === "TRANSFER" ? "Transferencia" : state.paymentMethod === "MIXED" ? "Mixto" : "Efectivo";

    const linesHtml = lines.length === 0
      ? '<div class="empty-state" style="padding:28px 12px"><img src="/empty-crate.jpg" alt="" style="width:120px;height:90px"/><h3>Ticket vacío</h3><p>Toca un producto del catálogo para añadirlo.</p></div>'
      : lines.map(l =>
        '<div class="cart-line">' +
        '<div class="cart-line-top">' +
        '<div><div class="cart-line-name">' + esc(l.product.name) + '</div>' +
        '<div class="tiny tabular">' + fmtMoney(l.product.salePrice) + ' / ' + esc(l.product.unit) + '</div></div>' +
        '<button type="button" class="btn btn-sm btn-danger" style="min-height:34px;padding:0 9px" data-rm="' + l.product.id + '" aria-label="Quitar">' + ICONS.close + '</button></div>' +
        '<div class="cart-line-bottom">' +
        '<div class="stepper">' +
        '<button type="button" data-dec="' + l.product.id + '" aria-label="Restar">' + ICONS.minus + '</button>' +
        '<span>' + fmtQty(l.qty) + '</span>' +
        '<button type="button" data-inc="' + l.product.id + '" aria-label="Sumar">' + ICONS.plus + '</button></div>' +
        '<strong class="tabular">' + fmtMoney(l.lineTotal) + '</strong></div></div>'
      ).join("");

    const footerHtml = (lines.length > 0 ? (
      '<div class="pay-collapse' + (state.payExpanded ? " open" : "") + '">' +
      '<button type="button" class="pay-toggle-btn" id="' + (forSheet ? "sh-" : "") + 'pos-pay-toggle">' +
      '<span>Pago: <strong>' + esc(methodLabel) + '</strong></span>' +
      '<span class="pay-chevron">' + ICONS.chevDown + '</span></button>' +
      '<div class="pay-body"><div class="pay-body-inner">' +
      '<div class="pay-methods">' +
      ["CASH", "TRANSFER", "MIXED"].map(m =>
        '<button type="button" class="chip' + (state.paymentMethod === m ? " active" : "") + '" style="font-size:12px;padding:0 6px" data-pay="' + m + '">' +
        (m === "CASH" ? "Efectivo" : m === "TRANSFER" ? "Transf." : "Mixto") + '</button>'
      ).join("") + '</div>' +
      (state.paymentMethod === "MIXED" ? (
        '<div class="row" style="margin-top:8px;gap:8px">' +
        '<div class="field" style="flex:1;margin:0"><label>Transferencia</label>' +
        '<input class="input tabular" id="' + (forSheet ? "sh-" : "") + 'pos-split-transfer" type="number" min="0" step="0.01" value="' + esc(state.splitTransfer) + '" placeholder="0.00"/></div>' +
        '<div class="field" style="flex:1;margin:0"><label>Efectivo</label>' +
        '<input class="input tabular" disabled value="' + fmtMoney(Math.max(0, total - Number(state.splitTransfer || 0))) + '"/></div></div>'
      ) : '') +
      '</div></div></div>' +
      (admin
        ? '<div class="row" style="gap:8px"><input class="input tabular" id="' + (forSheet ? "sh-" : "") + 'pos-discount" type="number" min="0" step="0.01" placeholder="Desc. (' + curCode() + ')" value="' + (state.cartDiscount > 0 ? esc(state.cartDiscount) : "") + '" style="min-height:40px"/>' +
          '<input class="input" id="' + (forSheet ? "sh-" : "") + 'pos-note" placeholder="Nota ticket" value="' + esc(state.cartNote) + '" style="min-height:40px"/></div>'
        : '<input class="input" id="' + (forSheet ? "sh-" : "") + 'pos-note" placeholder="Nota opcional del ticket" value="' + esc(state.cartNote) + '" style="min-height:40px"/>'
      )
    ) : '') +
      '<div class="row-between"><div><div class="tiny">' + (discount > 0 ? 'Subtotal ' + fmtMoney(subtotal) + ' · Desc. ' + fmtMoney(discount) : 'Total a cobrar') + '</div>' +
      '<div class="tabular" style="font-size:23px;font-weight:900;color:var(--primary)">' + fmtMoney(total) + '</div></div>' +
      (lines.length > 0 ? '<button type="button" class="btn btn-outline btn-sm" id="' + (forSheet ? "sh-" : "") + 'pos-clear-btn">Vaciar</button>' : '') + '</div>' +
      '<button type="button" class="btn btn-primary btn-block" id="' + (forSheet ? "sh-" : "") + 'pos-checkout-btn"' + (lines.length === 0 || !isOpen ? " disabled" : "") + '>' +
      ICONS.check + '<span>Cobrar ' + fmtMoney(total) + '</span></button>';

    return { linesHtml, footerHtml };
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

    const { linesHtml, footerHtml } = renderCartControlsInner(false);
    const { lines, total, totalUnits } = computeCartTotals();
    const statusText = (admin ? "Admin: " : "Dependiente: ") + d.currentUser.displayName +
      (isOpen ? " · Abierta " + fmtTime(d.activeCashSession.openedAt) : " · Caja cerrada");

    const activeAcc = getActivePosAccount();
    const cartPaneHtml = '<aside class="pos-cart">' +
      '<div class="pos-cart-header">' +
      '<div class="row-between">' +
      '<div style="min-width:0">' +
      '<div style="font-weight:800;font-size:17px;white-space:nowrap;overflow:hidden;text-overflow:ellipsis">' + esc(activeAcc ? activeAcc.name : d.settings.businessName) + '</div>' +
      '<div class="tiny" style="color:' + (isOpen ? "var(--positive)" : "var(--error)") + ';font-weight:700">' + esc(statusText) + '</div></div>' +
      '<span data-live-pill class="live-pill' + (state.online ? "" : " offline") + '">' +
      '<span class="live-dot' + (state.online ? "" : " offline") + '"></span>' + (state.online ? "En vivo" : "...") + '</span>' +
      '</div>' +
      '<div class="row" style="gap:8px">' +
      '<button type="button" class="btn ' + (isOpen ? "btn-soft" : "btn-positive") + ' btn-sm" style="flex:1" id="pos-register-btn">' +
      (isOpen ? ICONS.closure : ICONS.lockOpen) + '<span>' + (isOpen ? "Cerrar caja" : "Abrir Caja") + '</span></button>' +
      (activeAcc ? '<button type="button" class="btn btn-outline btn-sm" id="pos-consult-acc-btn" title="Consultar cuenta" aria-label="Consultar cuenta">' + ICONS.eye + '</button>' : '') +
      (activeAcc ? '<button type="button" class="btn btn-danger btn-sm" id="pos-del-acc-btn" title="Eliminar cuenta" aria-label="Eliminar cuenta">' + ICONS.trash + '</button>' : '') +
      '<button type="button" class="btn btn-outline btn-sm" id="pos-logout-btn">' + ICONS.logout + '<span>Salir</span></button>' +
      '</div></div>' +
      renderPosAccountsStrip(false) +
      '<div class="pos-cart-lines">' + linesHtml + '</div>' +
      '<div class="pos-cart-footer">' + footerHtml + '</div></aside>';

    const catsPaneHtml = '<aside class="pos-cats-pane" aria-label="Categorías">' +
      '<div class="pos-cats-title">CATEGORÍAS</div>' +
      '<div class="pos-cats-list">' +
      categories.map(c =>
        '<button type="button" class="pos-cat-btn' + (state.posCategory === c ? " active" : "") + '" data-pos-cat="' + esc(c) + '" title="' + esc(c) + '">' +
        '<span>' + esc(c) + '</span></button>'
      ).join("") +
      '</div></aside>';

    const mobileHeaderHtml = '<div class="pos-mobile-header">' +
      '<div class="row-between">' +
      '<div style="min-width:0;flex:1">' +
      '<div style="font-weight:800;font-size:17px;white-space:nowrap;overflow:hidden;text-overflow:ellipsis">Caja · ' + esc(d.settings.businessName) + '</div>' +
      '<div class="tiny" style="color:' + (isOpen ? "var(--positive)" : "var(--error)") + ';font-weight:700;white-space:nowrap;overflow:hidden;text-overflow:ellipsis">' + esc(statusText) + '</div></div>' +
      '<div class="row" style="gap:6px;flex-shrink:0">' +
      '<button type="button" class="btn ' + (isOpen ? "btn-soft" : "btn-positive") + ' btn-sm" id="mob-register-btn">' +
      (isOpen ? ICONS.closure : ICONS.lockOpen) + '<span>' + (isOpen ? "Cerrar" : "Abrir") + '</span></button>' +
      '<button type="button" class="btn btn-outline btn-icon" style="width:40px;min-width:40px;min-height:40px" id="mob-logout-btn" aria-label="Salir">' + ICONS.logout + '</button>' +
      '</div></div></div>';

    const catalogHtml = '<section class="pos-catalog">' +
      mobileHeaderHtml +
      '<div class="row" style="gap:8px">' +
      '<div class="search-box">' + ICONS.search + '<input class="input" id="pos-search" placeholder="Buscar producto..." value="' + esc(state.posSearch) + '"/></div>' +
      '<button type="button" class="btn btn-outline" id="pos-sort-btn" title="Ordenar">' + ICONS.sort + '<span>' + (state.posSortByPrice ? "Precio ↑" : "A–Z") + '</span></button>' +
      '</div>' +
      '<div class="chip-row pos-cats-mobile">' +
      categories.map(c => '<button type="button" class="chip' + (state.posCategory === c ? " active" : "") + '" data-pos-cat="' + esc(c) + '">' + esc(c) + '</button>').join("") +
      '</div>' +
      (isMultiAccountEnabled() ? '<div class="pos-cats-mobile">' + renderPosAccountsStrip(true) + '</div>' : '') +
      (!isOpen ? '<div class="closed-banner"><div class="row" style="gap:8px;min-width:0">' + ICONS.lockOpen + '<span><strong>Caja cerrada.</strong> Abre la caja para vender.</span></div><button type="button" class="btn btn-positive btn-sm" id="pos-banner-open">Abrir Caja</button></div>' : '') +
      '<div class="pos-grid">' +
      (products.length === 0
        ? '<div class="empty-state" style="grid-column:1/-1"><img src="/empty-crate.jpg" alt=""/><h3>Sin productos</h3><p>No hay productos que coincidan con tu búsqueda.</p></div>'
        : products.map(p => {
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
            '<div class="prod-tile-footer"><span class="prod-tile-price">' + fmtMoney(p.salePrice) + '</span><span class="prod-tile-unit">/' + esc(p.unit) + '</span></div></button>';
        }).join("")
      ) + '</div></section>';

    const mobileBarHtml = '<div class="pos-mobile-bar' + (admin ? " with-nav" : "") + '" id="mob-ticket-bar" role="button" tabindex="0">' +
      '<div class="row" style="gap:10px">' + ICONS.cart +
      '<div><div style="font-size:11.5px;opacity:0.86">' + (activeAcc ? esc(activeAcc.name) + " · " : "") + (lines.length === 0 ? "Vacío" : fmtQty(totalUnits) + " art. · " + lines.length + " prod.") + '</div>' +
      '<strong>' + fmtMoney(total) + '</strong></div></div>' +
      '<span class="btn btn-sm" style="background:rgba(255,255,255,0.18);color:#FFFFFF;pointer-events:none">Ver ticket</span></div>';

    return '<div class="pos-layout">' + cartPaneHtml + catsPaneHtml + catalogHtml + mobileBarHtml + '</div>';
  }

  async function executeCheckout(checkoutBtn) {
    const items = Object.keys(state.cart).map(pid => ({ productId: Number(pid), quantity: state.cart[pid] }));
    if (!items.length) return;
    if (checkoutBtn) checkoutBtn.disabled = true;
    try {
      const payload = {
        items,
        discountAmount: isAdmin() ? Number(state.cartDiscount || 0) : 0,
        note: state.cartNote,
        paymentMethod: state.paymentMethod,
        transferAmount: Number(state.splitTransfer || 0)
      };
      if (state.activePosAccountId) payload.accountId = state.activePosAccountId;
      const res = await api("/api/sales", { method: "POST", json: payload });
      state.activePosAccountId = null;
      clearLocalCartFields();
      closeModal();
      toast(res.message || "Venta cobrada");
      await refreshState(true);
      if (res.ticket) openTicketModal(res.ticket);
    } catch (err) {
      toast(err.message, true);
      if (checkoutBtn) checkoutBtn.disabled = false;
    }
  }

  function bindCartHandlers(container, prefix) {
    container.querySelectorAll("[data-inc]").forEach(b => {
      b.onclick = () => {
        const pid = Number(b.getAttribute("data-inc"));
        const p = (state.data.products || []).find(x => x.id === pid);
        if (!p) return;
        const next = (state.cart[pid] || 0) + 1;
        if (next > p.stock + 0.0001) { toast("Stock máximo disponible: " + fmtQty(p.stock) + " " + p.unit, true); return; }
        state.cart[pid] = next;
        syncActiveAccountToServer();
        if (prefix === "sh-") openMobileCartSheet();
        else render();
      };
    });
    container.querySelectorAll("[data-dec]").forEach(b => {
      b.onclick = () => {
        const pid = Number(b.getAttribute("data-dec"));
        const next = (state.cart[pid] || 0) - 1;
        if (next <= 0.0001) delete state.cart[pid]; else state.cart[pid] = next;
        syncActiveAccountToServer();
        if (prefix === "sh-") openMobileCartSheet();
        else render();
      };
    });
    container.querySelectorAll("[data-rm]").forEach(b => {
      b.onclick = () => {
        delete state.cart[Number(b.getAttribute("data-rm"))];
        syncActiveAccountToServer();
        if (prefix === "sh-") openMobileCartSheet();
        else render();
      };
    });
    const clearBtn = container.querySelector("#" + prefix + "pos-clear-btn");
    if (clearBtn) clearBtn.onclick = () => {
      clearLocalCartFields();
      syncActiveAccountToServer();
      if (prefix === "sh-") openMobileCartSheet(); else render();
    };
    const payToggle = container.querySelector("#" + prefix + "pos-pay-toggle");
    if (payToggle) payToggle.onclick = () => {
      state.payExpanded = !state.payExpanded;
      const payWrap = closestEl(payToggle, ".pay-collapse");
      if (payWrap) payWrap.classList.toggle("open", state.payExpanded);
    };
    container.querySelectorAll("[data-pay]").forEach(b => {
      b.onclick = () => {
        state.paymentMethod = b.getAttribute("data-pay");
        syncActiveAccountToServer();
        if (prefix === "sh-") openMobileCartSheet(); else render();
      };
    });
    const splitEl = container.querySelector("#" + prefix + "pos-split-transfer");
    if (splitEl) splitEl.oninput = () => { state.splitTransfer = splitEl.value; syncActiveAccountToServer(); };
    const discEl = container.querySelector("#" + prefix + "pos-discount");
    if (discEl) discEl.onchange = () => {
      state.cartDiscount = Number(discEl.value || 0);
      syncActiveAccountToServer();
      if (prefix === "sh-") openMobileCartSheet(); else render();
    };
    const noteEl = container.querySelector("#" + prefix + "pos-note");
    if (noteEl) noteEl.oninput = () => { state.cartNote = noteEl.value; syncActiveAccountToServer(); };

    const checkoutBtn = container.querySelector("#" + prefix + "pos-checkout-btn");
    if (checkoutBtn) checkoutBtn.onclick = () => executeCheckout(checkoutBtn);
  }

  function openMobileCartSheet() {
    state.mobileCartOpen = true;
    const activeAcc = getActivePosAccount();
    const { linesHtml, footerHtml } = renderCartControlsInner(true);
    openModal(
      '<div class="row-between" style="margin-bottom:8px"><h3 class="modal-title" style="margin:0">' + (activeAcc ? (activeAcc.kind === "TABLE" ? ICONS.restaurant : ICONS.person) : ICONS.cart) + ' ' + esc(activeAcc ? activeAcc.name : "Ticket actual") + '</h3>' +
      '<div class="row" style="gap:6px">' +
      (activeAcc ? '<button type="button" class="btn btn-outline btn-icon" style="width:38px;min-width:38px;min-height:38px" id="sh-consult-acc" aria-label="Consultar cuenta">' + ICONS.eye + '</button>' : '') +
      (activeAcc ? '<button type="button" class="btn btn-danger btn-icon" style="width:38px;min-width:38px;min-height:38px" id="sh-del-acc" aria-label="Eliminar cuenta">' + ICONS.trash + '</button>' : '') +
      '<button type="button" class="btn btn-outline btn-icon" style="width:38px;min-width:38px;min-height:38px" id="sh-close">' + ICONS.close + '</button></div></div>' +
      (isMultiAccountEnabled() ? '<div style="margin:-2px -4px 10px">' + renderPosAccountsStrip(false) + '</div>' : '') +
      '<div class="stack" style="gap:8px;max-height:42vh;max-height:42dvh;overflow-y:auto;-webkit-overflow-scrolling:touch;margin-bottom:12px">' + linesHtml + '</div>' +
      '<div class="stack" style="gap:8px">' + footerHtml + '</div>',
      (root) => {
        root.querySelector("#sh-close").onclick = () => { closeModal(); render(); };
        const consultBtn = root.querySelector("#sh-consult-acc");
        if (consultBtn && activeAcc) consultBtn.onclick = () => openPosAccountDetailModal(activeAcc);
        const delBtn = root.querySelector("#sh-del-acc");
        if (delBtn && activeAcc) delBtn.onclick = () => confirmDeletePosAccount(activeAcc);
        bindPosAccountStrip(root);
        bindCartHandlers(root, "sh-");
      }
    );
  }

  function bindPos() {
    const isOpen = !!state.data.activeCashSession;
    const activeAcc = getActivePosAccount();
    document.getElementById("pos-logout-btn").onclick = confirmLogout;
    document.getElementById("pos-register-btn").onclick = () => isOpen ? openCloseRegisterModal() : openStartRegisterModal();
    const consultBtn = document.getElementById("pos-consult-acc-btn");
    if (consultBtn && activeAcc) consultBtn.onclick = () => openPosAccountDetailModal(activeAcc);
    const delAccBtn = document.getElementById("pos-del-acc-btn");
    if (delAccBtn && activeAcc) delAccBtn.onclick = () => confirmDeletePosAccount(activeAcc);
    const mobLogout = document.getElementById("mob-logout-btn");
    if (mobLogout) mobLogout.onclick = confirmLogout;
    const mobReg = document.getElementById("mob-register-btn");
    if (mobReg) mobReg.onclick = () => isOpen ? openCloseRegisterModal() : openStartRegisterModal();
    const mobBar = document.getElementById("mob-ticket-bar");
    if (mobBar) mobBar.onclick = openMobileCartSheet;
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
        syncActiveAccountToServer();
        render();
      };
    });
    bindPosAccountStrip(document);
    bindCartHandlers(document, "");
  }

  function openStartRegisterModal() {
    openModal(
      '<h3 class="modal-title">' + ICONS.lockOpen + ' Abrir Caja</h3>' +
      '<div class="field"><label>Fondo inicial en efectivo (' + curCode() + ')</label>' +
      '<input class="input tabular" id="reg-open-cash" type="number" min="0" step="0.01" value="0"/></div>' +
      '<div class="field"><label>Nota opcional</label><input class="input" id="reg-open-note" placeholder="Ej. Turno mañana"/></div>' +
      '<div class="modal-actions">' +
      '<button type="button" class="btn btn-outline" id="reg-cancel">Cancelar</button>' +
      '<button type="button" class="btn btn-positive" id="reg-save">Abrir Caja</button></div>',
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
            closeModal(); toast("Caja abierta correctamente."); await refreshState(true);
          } catch (err) { toast(err.message, true); }
        };
      }
    );
  }

  function openCloseRegisterModal() {
    const pv = state.data.shiftPreview || {};
    openModal(
      '<h3 class="modal-title">' + ICONS.closure + ' Cerrar Caja</h3>' +
      '<div class="stack" style="gap:8px;margin-bottom:12px">' +
      '<div class="list-item"><span>Fondo inicial</span><strong class="tabular">' + fmtMoney(pv.openingCash) + '</strong></div>' +
      '<div class="list-item"><span>Ventas del turno (' + (pv.saleTicketsCount || 0) + ' tickets)</span><strong class="tabular">' + fmtMoney(pv.totalSales) + '</strong></div>' +
      '<div class="list-item"><span>Efectivo esperado en caja</span><strong class="tabular" style="color:var(--positive)">' + fmtMoney(pv.expectedCash) + '</strong></div>' +
      '<div class="list-item"><span>Transferencias recibidas</span><strong class="tabular">' + fmtMoney(pv.transferSales) + '</strong></div>' +
      '</div>' +
      '<div class="field"><label>Efectivo contado físicamente (' + curCode() + ')</label>' +
      '<input class="input tabular" id="reg-counted" type="number" min="0" step="0.01" placeholder="Opcional"/></div>' +
      '<div class="field"><label>Nota de cierre</label><input class="input" id="reg-close-note" placeholder="Observaciones"/></div>' +
      '<div class="modal-actions">' +
      '<button type="button" class="btn btn-outline" id="reg-cancel">Cancelar</button>' +
      '<button type="button" class="btn btn-primary" id="reg-save">Confirmar Cierre</button></div>',
      (root) => {
        root.querySelector("#reg-cancel").onclick = closeModal;
        root.querySelector("#reg-save").onclick = async () => {
          const rawCounted = root.querySelector("#reg-counted").value;
          try {
            await api("/api/register/close", {
              method: "POST",
              json: {
                openingCash: pv.openingCash || 0,
                countedCash: rawCounted !== "" ? Number(rawCounted) : null,
                note: root.querySelector("#reg-close-note").value.trim()
              }
            });
            closeModal(); toast("Cierre de caja guardado."); await refreshState(true);
          } catch (err) { toast(err.message, true); }
        };
      }
    );
  }

  function openTicketModal(ticket) {
    const itemsHtml = (ticket.items || []).map(it =>
      '<div class="row-between" style="font-size:13.5px"><span>' + fmtQty(it.quantity) + '× ' + esc(it.name) + '</span><strong class="tabular">' + fmtMoney(it.lineTotal) + '</strong></div>'
    ).join("");
    openModal(
      '<h3 class="modal-title">' + ICONS.print + ' Ticket ' + esc(ticket.ticketNumber) + '</h3>' +
      '<div class="muted" style="margin-bottom:10px">' + fmtDateTime(ticket.timestamp) + ' · ' + esc(ticket.cashierName) + '</div>' +
      '<div class="stack" style="gap:7px;padding:13px;background:var(--surface-low);border-radius:14px;border:1px solid var(--border)">' +
      itemsHtml +
      '<hr style="border:none;border-top:1px dashed var(--border);margin:4px 0"/>' +
      '<div class="row-between"><strong>TOTAL</strong><strong class="tabular" style="font-size:19px;color:var(--primary)">' + fmtMoney(ticket.total) + '</strong></div>' +
      '<div class="tiny tabular">Método: ' + esc(ticket.paymentMethodLabel) + ' · Efectivo: ' + fmtMoney(ticket.cashAmount) + ' · Transf.: ' + fmtMoney(ticket.transferAmount) + '</div>' +
      (ticket.note ? '<div class="tiny">Nota: ' + esc(ticket.note) + '</div>' : '') +
      '</div>' +
      '<div class="modal-actions">' +
      '<button type="button" class="btn btn-outline" id="tk-close">Cerrar</button>' +
      '<button type="button" class="btn btn-primary" id="tk-print">' + ICONS.print + '<span>Imprimir Ticket</span></button></div>',
      (root) => {
        root.querySelector("#tk-close").onclick = closeModal;
        root.querySelector("#tk-print").onclick = () => printTicket(ticket);
      }
    );
  }

  function printTicket(ticket) {
    const s = state.data.settings;
    document.getElementById("print-root").innerHTML = '<div class="print-ticket">' +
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

  /* ===================== HOME (INICIO) ===================== */
  function renderHome() {
    const d = state.data;
    const ts = d.todaySummary || {};
    const ov = d.overview || {};
    const lowStock = (d.products || []).filter(p => p.isLowStock).slice(0, 6);
    const movs = (d.todayMovements || []).slice(0, 8);
    return '<div class="page-wrap stack">' +
      '<div class="page-header">' +
      '<div><h1 class="page-title">' + esc(d.settings.businessName) + '</h1>' +
      '<p class="page-sub">Hoy · ' + esc(d.todayKey) + '</p></div>' +
      '<div class="header-actions">' +
      '<span data-live-pill class="live-pill' + (state.online ? "" : " offline") + '"><span class="live-dot' + (state.online ? "" : " offline") + '"></span>' + (state.online ? "En línea · tiempo real" : "Reconectando...") + '</span>' +
      '<button type="button" class="btn btn-soft btn-sm" id="home-print-day">' + ICONS.print + '<span>Imprimir</span></button>' +
      '</div></div>' +

      '<div class="hero anim-card">' +
      '<img src="/banner.jpg" alt="" class="hero-bg"/>' +
      '<div class="hero-scrim"></div>' +
      '<div class="hero-inner">' +
      '<span class="hero-pill">' + ICONS.trend + ' Ganancia neta de hoy</span>' +
      '<div class="hero-amount">' + fmtMoney(ts.netProfit) + '</div>' +
      '<div class="hero-stats">' +
      '<div class="hero-stat"><small>Ventas hoy</small><strong>' + fmtMoney(ts.salesRevenue) + '</strong></div>' +
      '<div class="hero-stat"><small>Mermas hoy</small><strong>' + fmtMoney(ts.shrinkageCost) + '</strong></div>' +
      '<div class="hero-stat"><small>Margen neto</small><strong>' + Math.round(ts.profitMarginPercent || 0) + '%</strong></div>' +
      '</div></div></div>' +

      '<div class="card anim-card">' +
      '<div class="row-between wrap"><div class="row" style="gap:10px"><span class="icon-box">' + ICONS.cash + '</span>' +
      '<div><h2 class="card-title" style="margin:0">Dinero total en caja hoy</h2><div class="tiny">Desglose por método de pago</div></div></div>' +
      '<strong class="tabular" style="font-size:21px;color:var(--primary)">' + fmtMoney(ts.salesRevenue) + '</strong></div>' +
      '<div class="cash-split-grid">' +
      '<div class="split-tile"><span class="icon-box pos">' + ICONS.cash + '</span><div><small>Efectivo</small><strong>' + fmtMoney(ts.cashSales) + '</strong></div></div>' +
      '<div class="split-tile"><span class="icon-box">' + ICONS.bank + '</span><div><small>Transferencia</small><strong>' + fmtMoney(ts.transferSales) + '</strong></div></div>' +
      '</div></div>' +

      '<div class="grid-4">' +
      '<div class="kpi-card"><div class="kpi-label">Productos</div><div class="kpi-value">' + (ov.productCount || 0) + '</div></div>' +
      '<div class="kpi-card"><div class="kpi-label">Stock bajo</div><div class="kpi-value warn">' + (ov.lowStockCount || 0) + '</div></div>' +
      '<div class="kpi-card"><div class="kpi-label">Valor inventario</div><div class="kpi-value">' + fmtMoney(ov.inventoryCostValue) + '</div></div>' +
      '<div class="kpi-card"><div class="kpi-label">Ganancia potencial</div><div class="kpi-value pos">' + fmtMoney(ov.potentialProfit) + '</div></div>' +
      '</div>' +

      '<div class="quick-actions-grid">' +
      '<button type="button" class="qa-tile" data-home-move="SALE"><span class="icon-box">' + ICONS.pos + '</span><span>Vender</span></button>' +
      '<button type="button" class="qa-tile" data-home-move="RESTOCK"><span class="icon-box pos">' + ICONS.plus + '</span><span>Surtir</span></button>' +
      '<button type="button" class="qa-tile" data-home-move="ADJUSTMENT_OUT"><span class="icon-box warn">' + ICONS.minus + '</span><span>Rebajar</span></button>' +
      '<button type="button" class="qa-tile" data-home-move="SHRINKAGE"><span class="icon-box err">' + ICONS.warn + '</span><span>Merma</span></button>' +
      '</div>' +

      '<div class="grid-2">' +
      '<div class="card"><h2 class="card-title">' + ICONS.warn + ' Alertas de stock bajo</h2>' +
      (lowStock.length === 0 ? '<p class="muted">Todo el inventario tiene buen nivel de existencias.</p>' :
        '<div class="stack" style="gap:8px">' + lowStock.map(p =>
          '<div class="list-item"><div><strong>' + esc(p.name) + '</strong><div class="tiny tabular">' + fmtQty(p.stock) + ' / mín. ' + fmtQty(p.minStock) + ' ' + esc(p.unit) + '</div></div>' +
          '<button type="button" class="btn btn-soft btn-sm" data-restock="' + p.id + '">Surtir</button></div>'
        ).join("") + '</div>'
      ) + '</div>' +
      '<div class="card"><h2 class="card-title">' + ICONS.reports + ' Movimientos de hoy</h2>' +
      (movs.length === 0 ? '<div class="empty-state" style="padding:14px"><img src="/empty-crate.jpg" alt="" style="width:118px;height:88px"/><p>Registra una venta, entrada o merma para ver el resumen del día.</p></div>' :
        '<div class="stack" style="gap:8px">' + movs.map(m =>
          '<div class="list-item"><div><strong>' + esc(m.productName) + '</strong> <span class="badge ' + (m.type === "SALE" ? "sale" : m.type === "SHRINKAGE" ? "shrink" : "primary") + '">' + esc(m.typeBadge) + '</span>' +
          '<div class="tiny tabular">' + fmtTime(m.timestamp) + ' · ' + fmtQty(m.quantity) + ' ' + esc(m.unit) + (m.performedBy ? ' · ' + esc(m.performedBy) : '') + '</div></div>' +
          '<strong class="tabular">' + fmtMoney(m.totalAmount) + '</strong></div>'
        ).join("") + '</div>'
      ) + '</div></div></div>';
  }

  function bindHome() {
    const pBtn = document.getElementById("home-print-day");
    if (pBtn) pBtn.onclick = printDailyReport;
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

  /* ===================== INVENTORY (INVENTARIO) ===================== */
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
      '<button type="button" class="btn btn-outline btn-sm" id="inv-print-btn">' + ICONS.print + '<span>Imprimir</span></button>' +
      '</div></div>' +
      '<div class="card stack" style="gap:10px">' +
      '<div class="row wrap">' +
      '<div class="search-box">' + ICONS.search + '<input class="input" id="inv-search" placeholder="Buscar producto o categoría..." value="' + esc(state.invSearch) + '"/></div>' +
      '<button type="button" class="chip' + (state.invLowOnly ? " active" : "") + '" id="inv-low-toggle">' + ICONS.warn + '<span>Solo stock bajo</span></button></div>' +
      '<div class="chip-row">' + cats.map(c => '<button type="button" class="chip' + (state.invCategory === c ? " active" : "") + '" data-inv-cat="' + esc(c) + '">' + esc(c) + '</button>').join("") + '</div>' +
      '</div>' +
      '<div class="grid-2">' +
      (list.length === 0
        ? '<div class="card" style="grid-column:1/-1"><div class="empty-state"><img src="/empty-crate.jpg" alt=""/><h3>Tu inventario está listo</h3><p>Agrega tu primer producto o cambia los filtros de búsqueda.</p></div></div>'
        : list.map(p => {
          const img = safeImgSrc(p.imageFileName);
          const color = categoryColor(p.category);
          return '<div class="prod-row">' +
            '<div class="prod-thumb" style="' + (img ? "" : "background:" + color + "1A;color:" + color + ";border-color:" + color + "33") + '">' +
            (img ? '<img src="' + img + '" alt="" loading="lazy"/>' : ICONS.inventory) + '</div>' +
            '<div style="flex:1;min-width:0">' +
            '<div class="row-between"><strong style="font-size:15px">' + esc(p.name) + '</strong>' +
            '<span class="badge tabular ' + (p.stock <= 0 ? "shrink" : p.isLowStock ? "warn" : "primary") + '">' + fmtQty(p.stock) + ' ' + esc(p.unit) + '</span></div>' +
            '<div class="tiny tabular" style="margin:3px 0 8px">' + esc(p.category) + ' · Costo: ' + fmtMoney(p.costPrice) + ' · Venta: <strong>' + fmtMoney(p.salePrice) + '</strong> · Margen: ' + Math.round(p.marginPercent || 0) + '%</div>' +
            '<div class="row wrap" style="gap:6px">' +
            '<button type="button" class="btn btn-outline btn-sm" data-edit="' + p.id + '">' + ICONS.edit + '<span>Editar</span></button>' +
            '<button type="button" class="btn btn-positive btn-sm" data-mv-type="RESTOCK" data-mv-id="' + p.id + '">Surtir</button>' +
            '<button type="button" class="btn btn-soft btn-sm" data-mv-type="SALE" data-mv-id="' + p.id + '">Vender</button>' +
            '<button type="button" class="btn btn-danger btn-sm" data-mv-type="SHRINKAGE" data-mv-id="' + p.id + '">Merma</button>' +
            '</div></div></div>';
        }).join("")
      ) + '</div></div>';
  }

  function bindInventory() {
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
      '<h3 class="modal-title">' + (isEdit ? ICONS.edit : ICONS.plus) + ' ' + (isEdit ? "Editar producto" : "Nuevo producto") + '</h3>' +
      '<div class="field"><label>Foto del producto (opcional)</label>' +
      '<div class="row" style="gap:12px"><div class="prod-thumb" id="pm-preview">' + (existingImg ? '<img src="' + existingImg + '"/>' : ICONS.camera) + '</div>' +
      '<div class="stack" style="gap:6px;flex:1"><input type="file" id="pm-file" accept="image/*"/>' +
      (existingImg ? '<button type="button" class="btn btn-danger btn-sm" id="pm-rm-photo">' + ICONS.trash + '<span>Quitar foto</span></button>' : '') + '</div></div></div>' +
      '<div class="field"><label>Nombre</label><input class="input" id="pm-name" value="' + esc(product ? product.name : "") + '"/></div>' +
      '<div class="grid-2">' +
      '<div class="field"><label>Categoría</label><select class="select" id="pm-cat">' + cats.map(c => '<option' + (product && product.category === c ? " selected" : "") + '>' + esc(c) + '</option>').join("") + '</select></div>' +
      '<div class="field"><label>Unidad</label><select class="select" id="pm-unit">' + units.map(u => '<option' + (product && product.unit === u ? " selected" : "") + '>' + esc(u) + '</option>').join("") + '</select></div></div>' +
      '<div class="grid-2">' +
      '<div class="field"><label>Precio costo (' + curCode() + ')</label><input class="input tabular" id="pm-cost" type="number" min="0" step="0.01" value="' + esc(product ? product.costPrice : "") + '"/></div>' +
      '<div class="field"><label>Precio venta (' + curCode() + ')</label><input class="input tabular" id="pm-sale" type="number" min="0" step="0.01" value="' + esc(product ? product.salePrice : "") + '"/></div></div>' +
      '<div class="grid-2">' +
      (isEdit ? '' : '<div class="field"><label>Stock inicial</label><input class="input tabular" id="pm-stock" type="number" min="0" step="0.01" value="0"/></div>') +
      '<div class="field"><label>Stock mínimo (alerta)</label><input class="input tabular" id="pm-min" type="number" min="0" step="0.01" value="' + esc(product ? product.minStock : "5") + '"/></div></div>' +
      '<div class="field"><label>Notas</label><input class="input" id="pm-notes" value="' + esc(product ? product.notes : "") + '"/></div>' +
      '<div class="modal-actions">' +
      (isEdit ? '<button type="button" class="btn btn-danger" id="pm-del" style="margin-right:auto">' + ICONS.trash + '<span>Eliminar</span></button>' : '') +
      '<button type="button" class="btn btn-outline" id="pm-cancel">Cancelar</button>' +
      '<button type="button" class="btn btn-primary" id="pm-save">Guardar</button></div>',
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
        if (rmBtn) rmBtn.onclick = () => { removePhoto = true; photoBase64 = ""; root.querySelector("#pm-preview").innerHTML = ICONS.camera; };
        const delBtn = root.querySelector("#pm-del");
        if (delBtn) delBtn.onclick = async () => {
          if (!confirm("¿Eliminar \"" + product.name + "\" del catálogo?")) return;
          try { await api("/api/products/" + product.id, { method: "DELETE" }); closeModal(); toast("Producto eliminado."); await refreshState(true); }
          catch (err) { toast(err.message, true); }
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
      '<h3 class="modal-title">' + ICONS.inventory + ' Registrar movimiento</h3>' +
      '<div class="field"><label>Producto</label><select class="select" id="mv-prod">' +
      prods.map(p => '<option value="' + p.id + '"' + (p.id === selId ? " selected" : "") + '>' + esc(p.name) + ' (' + fmtQty(p.stock) + ' ' + esc(p.unit) + ')</option>').join("") + '</select></div>' +
      '<div class="field"><label>Tipo</label><select class="select" id="mv-type">' +
      '<option value="SALE"' + (initialType === "SALE" ? " selected" : "") + '>Venta</option>' +
      '<option value="RESTOCK"' + (initialType === "RESTOCK" ? " selected" : "") + '>Entrada / Surtido</option>' +
      '<option value="ADJUSTMENT_OUT"' + (initialType === "ADJUSTMENT_OUT" ? " selected" : "") + '>Rebaja manual</option>' +
      '<option value="SHRINKAGE"' + (initialType === "SHRINKAGE" ? " selected" : "") + '>Merma</option>' +
      '<option value="ADJUSTMENT_IN"' + (initialType === "ADJUSTMENT_IN" ? " selected" : "") + '>Ajuste positivo</option></select></div>' +
      '<div class="field"><label>Cantidad</label><input class="input tabular" id="mv-qty" type="number" min="0.01" step="0.01" value="1"/></div>' +
      '<div class="field"><label>Motivo / nota</label><select class="select" id="mv-reason-sel"></select>' +
      '<input class="input" id="mv-reason" placeholder="Detalle opcional" style="margin-top:6px"/></div>' +
      '<div class="modal-actions"><button type="button" class="btn btn-outline" id="mv-cancel">Cancelar</button>' +
      '<button type="button" class="btn btn-primary" id="mv-save">Guardar</button></div>',
      (root) => {
        const typeEl = root.querySelector("#mv-type");
        const reasonSel = root.querySelector("#mv-reason-sel");
        function syncReasons() {
          const t = typeEl.value;
          const list = t === "SHRINKAGE" ? shrinkReasons : t === "ADJUSTMENT_OUT" ? reduceReasons : [];
          reasonSel.style.display = list.length ? "block" : "none";
          reasonSel.innerHTML = list.map(r => '<option>' + esc(r) + '</option>').join("");
        }
        typeEl.onchange = syncReasons; syncReasons();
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

  /* ===================== REPORTS (REPORTES) ===================== */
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

    const chartSvg = '<svg viewBox="0 0 420 154" style="width:100%;height:156px;display:block">' +
      '<line x1="8" y1="122" x2="412" y2="122" stroke="var(--border)" stroke-width="1"/>' +
      trend.map((pt, idx) => {
        const x = 18 + idx * 58;
        const hSales = Math.max(2, ((pt.sales || 0) / maxTrend) * 105);
        const hNet = Math.max(2, (Math.max(0, pt.netProfit || 0) / maxTrend) * 105);
        const hSh = Math.max(2, ((pt.shrinkage || 0) / maxTrend) * 105);
        const delay = (idx * 45) + "ms";
        return '<rect class="chart-bar" style="animation-delay:' + delay + '" x="' + x + '" y="' + (122 - hSales) + '" width="12" height="' + hSales + '" rx="4" fill="var(--primary)"><title>' + esc(pt.label) + ' Ventas: ' + fmtMoney(pt.sales) + '</title></rect>' +
          '<rect class="chart-bar" style="animation-delay:' + delay + '" x="' + (x + 14) + '" y="' + (122 - hNet) + '" width="12" height="' + hNet + '" rx="4" fill="var(--positive)"><title>' + esc(pt.label) + ' Ganancia: ' + fmtMoney(pt.netProfit) + '</title></rect>' +
          '<rect class="chart-bar" style="animation-delay:' + delay + '" x="' + (x + 28) + '" y="' + (122 - hSh) + '" width="12" height="' + hSh + '" rx="4" fill="var(--error)"><title>' + esc(pt.label) + ' Mermas: ' + fmtMoney(pt.shrinkage) + '</title></rect>' +
          '<text x="' + (x + 20) + '" y="142" font-size="11.5" font-weight="600" fill="var(--muted)" text-anchor="middle">' + esc(pt.label) + '</text>';
      }).join("") + '</svg>';

    return '<div class="page-wrap stack">' +
      '<div class="page-header">' +
      '<div><h1 class="page-title">Reportes</h1><p class="page-sub">Análisis financiero y cierres de caja</p></div>' +
      '<div class="header-actions">' +
      '<button type="button" class="btn btn-outline btn-icon" id="rep-prev" aria-label="Día anterior">' + ICONS.chevLeft + '</button>' +
      '<input type="date" class="input" id="rep-date" value="' + esc(d.selectedDateKey) + '" style="width:auto;min-height:42px"/>' +
      '<button type="button" class="btn btn-outline btn-icon" id="rep-next" aria-label="Día siguiente">' + ICONS.chevRight + '</button>' +
      '<button type="button" class="btn btn-primary btn-sm" id="rep-print">' + ICONS.print + '<span>Imprimir</span></button>' +
      '</div></div>' +
      '<div class="grid-4">' +
      '<div class="kpi-card"><div class="kpi-label">Ventas</div><div class="kpi-value">' + fmtMoney(s.salesRevenue) + '</div><div class="tiny tabular">Efect.: ' + fmtMoney(s.cashSales) + ' · Transf.: ' + fmtMoney(s.transferSales) + '</div></div>' +
      '<div class="kpi-card"><div class="kpi-label">Ganancia bruta</div><div class="kpi-value pos">' + fmtMoney(s.grossProfit) + '</div></div>' +
      '<div class="kpi-card"><div class="kpi-label">Mermas</div><div class="kpi-value err">' + fmtMoney(s.shrinkageCost) + '</div></div>' +
      '<div class="kpi-card"><div class="kpi-label">Ganancia neta</div><div class="kpi-value pos">' + fmtMoney(s.netProfit) + '</div></div></div>' +
      '<div class="grid-2">' +
      '<div class="card"><h2 class="card-title">' + ICONS.reports + ' Tendencia últimos 7 días</h2>' + chartSvg +
      '<div class="row wrap tiny" style="margin-top:6px"><span style="color:var(--primary)">● Ventas</span><span style="color:var(--positive)">● Ganancia neta</span><span style="color:var(--error)">● Mermas</span></div></div>' +
      '<div class="card"><h2 class="card-title">' + ICONS.warn + ' Desglose de mermas</h2>' +
      (shrink.length === 0 ? '<p class="muted">Sin mermas registradas este día.</p>' :
        shrink.map(r => '<div style="margin-bottom:10px"><div class="row-between"><span>' + esc(r.reason) + ' (' + r.count + ')</span><strong class="tabular">' + fmtMoney(r.cost) + '</strong></div>' +
          '<div class="bar-track"><div class="bar-fill" style="width:' + Math.round((r.share || 0) * 100) + '%"></div></div></div>').join("")
      ) + '</div></div>' +
      '<div class="grid-2">' +
      '<div class="card"><h2 class="card-title">' + ICONS.trend + ' Productos más vendidos</h2>' +
      (top.length === 0 ? '<p class="muted">Sin ventas este día.</p>' :
        '<div class="stack" style="gap:8px">' + top.map((t, i) =>
          '<div class="list-item"><div class="row" style="gap:10px"><span class="rank-badge">#' + (i + 1) + '</span>' +
          '<div><strong>' + esc(t.productName) + '</strong><div class="tiny tabular">' + fmtQty(t.quantity) + ' ' + esc(t.unit) + '</div></div></div>' +
          '<strong class="tabular">' + fmtMoney(t.revenue) + '</strong></div>'
        ).join("") + '</div>'
      ) + '</div>' +
      '<div class="card"><h2 class="card-title">' + ICONS.closure + ' Cierres de caja del día</h2>' +
      (closures.length === 0 ? '<p class="muted">Sin cierres de caja en esta fecha.</p>' :
        '<div class="stack" style="gap:8px">' + closures.map(c =>
          '<div class="list-item"><div><strong>' + fmtTime(c.closedAt) + ' · ' + esc(c.closedByName) + '</strong><div class="tiny tabular">Ventas: ' + fmtMoney(c.totalSales) + ' · Dif.: ' + fmtMoney(c.difference) + '</div></div>' +
          '<button type="button" class="btn btn-soft btn-sm" data-closure="' + c.id + '">Ver</button></div>'
        ).join("") + '</div>'
      ) + '</div></div>' +
      '<div class="card stack" style="gap:10px">' +
      '<div class="row-between wrap"><h2 class="card-title" style="margin:0">Movimientos del día (' + movs.length + ')</h2>' +
      '<div class="row wrap">' +
      '<select class="select" id="rep-filter" style="width:auto;min-height:40px">' +
      '<option value="ALL"' + (state.reportFilter === "ALL" ? " selected" : "") + '>Todos</option>' +
      '<option value="SALE"' + (state.reportFilter === "SALE" ? " selected" : "") + '>Ventas</option>' +
      '<option value="RESTOCK"' + (state.reportFilter === "RESTOCK" ? " selected" : "") + '>Entradas</option>' +
      '<option value="ADJUSTMENT_OUT"' + (state.reportFilter === "ADJUSTMENT_OUT" ? " selected" : "") + '>Rebajas</option>' +
      '<option value="SHRINKAGE"' + (state.reportFilter === "SHRINKAGE" ? " selected" : "") + '>Mermas</option></select>' +
      '<input class="input" id="rep-search" placeholder="Filtrar..." value="' + esc(state.reportSearch) + '" style="width:170px;min-height:40px"/></div></div>' +
      (movs.length === 0 ? '<p class="muted">No hay movimientos para mostrar.</p>' :
        '<div class="stack" style="gap:8px">' + movs.map(m =>
          '<div class="list-item"><div><strong>' + esc(m.productName) + '</strong> <span class="badge ' + (m.type === "SALE" ? "sale" : m.type === "SHRINKAGE" ? "shrink" : "primary") + '">' + esc(m.typeBadge) + '</span>' +
          '<div class="tiny tabular">' + fmtTime(m.timestamp) + ' · ' + fmtQty(m.quantity) + ' ' + esc(m.unit) + ' · ' + esc(m.paymentMethodLabel || "") + (m.reason ? ' · ' + esc(m.reason) : '') + (m.performedBy ? ' · ' + esc(m.performedBy) : '') + '</div></div>' +
          '<div class="row"><strong class="tabular">' + fmtMoney(m.totalAmount) + '</strong>' +
          '<button type="button" class="btn btn-danger btn-sm" data-undo="' + m.id + '">' + ICONS.undo + '<span>Revertir</span></button></div></div>'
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
        '<h3 class="modal-title">' + ICONS.closure + ' Cierre · ' + fmtDateTime(c.closedAt) + '</h3>' +
        '<div class="stack" style="gap:7px">' +
        '<div class="list-item"><span>Responsable</span><strong>' + esc(c.closedByName) + '</strong></div>' +
        '<div class="list-item"><span>Ventas</span><strong class="tabular">' + fmtMoney(c.totalSales) + '</strong></div>' +
        '<div class="list-item"><span>Ganancia neta</span><strong class="tabular" style="color:var(--positive)">' + fmtMoney(c.netProfit) + '</strong></div>' +
        '<div class="list-item"><span>Esperado en caja</span><strong class="tabular">' + fmtMoney(c.expectedCash) + '</strong></div>' +
        '<div class="list-item"><span>Contado</span><strong class="tabular">' + (c.countedCash != null ? fmtMoney(c.countedCash) : "—") + '</strong></div>' +
        '<div class="list-item"><span>Diferencia</span><strong class="tabular">' + fmtMoney(c.difference) + '</strong></div>' +
        '</div><div class="modal-actions"><button type="button" class="btn btn-primary" id="cl-ok">Cerrar</button></div>',
        (r) => { r.querySelector("#cl-ok").onclick = closeModal; }
      );
    });
  }

  function printDailyReport() {
    const d = state.data;
    const s = d.selectedDaySummary || {};
    document.getElementById("print-root").innerHTML = '<div class="print-report"><h2>' + esc(d.settings.businessName) + ' — Reporte diario (' + esc(d.selectedDateKey) + ')</h2>' +
      '<p>Ventas: <strong>' + fmtMoney(s.salesRevenue) + '</strong> (Efectivo: ' + fmtMoney(s.cashSales) + ' · Transf.: ' + fmtMoney(s.transferSales) + ') | Mermas: <strong>' + fmtMoney(s.shrinkageCost) + '</strong> | Ganancia neta: <strong>' + fmtMoney(s.netProfit) + '</strong></p>' +
      '<table><thead><tr><th>Hora</th><th>Producto</th><th>Tipo</th><th>Cantidad</th><th>Total</th><th>Pago</th></tr></thead><tbody>' +
      (d.selectedDayMovements || []).map(m =>
        '<tr><td>' + fmtTime(m.timestamp) + '</td><td>' + esc(m.productName) + '</td><td>' + esc(m.typeLabel) + '</td><td>' + fmtQty(m.quantity) + ' ' + esc(m.unit) + '</td><td>' + fmtMoney(m.totalAmount) + '</td><td>' + esc(m.paymentMethodLabel || "") + '</td></tr>'
      ).join("") + '</tbody></table></div>';
    window.print();
  }

  function printInventoryReport() {
    const d = state.data;
    document.getElementById("print-root").innerHTML = '<div class="print-report"><h2>' + esc(d.settings.businessName) + ' — Inventario actual (' + esc(d.todayKey) + ')</h2>' +
      '<table><thead><tr><th>Producto</th><th>Categoría</th><th>Stock</th><th>Costo</th><th>Venta</th></tr></thead><tbody>' +
      (d.products || []).map(p =>
        '<tr><td>' + esc(p.name) + '</td><td>' + esc(p.category) + '</td><td>' + fmtQty(p.stock) + ' ' + esc(p.unit) + '</td><td>' + fmtMoney(p.costPrice) + '</td><td>' + fmtMoney(p.salePrice) + '</td></tr>'
      ).join("") + '</tbody></table></div>';
    window.print();
  }

  /* ===================== SETTINGS / USERS / BUSINESS ===================== */
  function renderSettings() {
    const d = state.data;
    const s = d.settings;
    let body = "";
    if (state.settingsSubTab === 0) {
      const devLabel = (s.storeModeEnabled && s.restaurantModeEnabled) ? "Tienda + Restaurante"
        : s.storeModeEnabled ? "Modo Tienda"
        : s.restaurantModeEnabled ? "Modo Restaurante"
        : "Estándar";
      body = '<div class="grid-2">' +
        '<div class="card stack">' +
        '<h2 class="card-title">' + ICONS.shield + ' Licencia de Mercadito</h2>' +
        '<div class="list-item"><div><strong>' + esc(s.licensePlanLabel) + '</strong>' +
        '<div class="tiny tabular" id="license-countdown-text">' + (s.licenseIsPro ? "Sin fecha de caducidad" : fmtRemaining(s.licenseRemainingMillis)) + '</div></div>' +
        '<span class="badge primary">' + (s.licenseIsPro ? "PRO" : "ACTIVA") + '</span></div>' +
        '<button type="button" class="btn btn-soft btn-block" id="set-renew-btn">' + ICONS.shield + '<span>Renovar licencia</span></button></div>' +
        '<div class="card stack">' +
        '<div class="row-between"><h2 class="card-title" style="margin:0">' + ICONS.code + ' Desarrollador</h2>' +
        '<span class="badge' + ((s.storeModeEnabled || s.restaurantModeEnabled) ? " primary" : "") + '">' + esc(devLabel) + '</span></div>' +
        '<p class="muted" style="margin:0">Exclusivo del dueño con la contraseña maestra de activación. Permite activar Modo Tienda (Clientes) y/o Modo Restaurante (Mesas).</p>' +
        '<button type="button" class="btn btn-outline btn-block" id="set-dev-btn">' + ICONS.code + '<span>Abrir opciones de Desarrollador</span></button></div>' +
        '<div class="card stack">' +
        '<h2 class="card-title">' + ICONS.sun + ' Apariencia y moneda</h2>' +
        '<div class="seg-row" style="margin-bottom:0">' +
        [
          { id: "SYSTEM", label: "Sistema", icon: ICONS.auto },
          { id: "LIGHT", label: "Claro", icon: ICONS.sun },
          { id: "DARK", label: "Oscuro", icon: ICONS.moon }
        ].map(t =>
          '<button type="button" class="seg-btn' + (s.themeMode === t.id ? " active" : "") + '" data-theme-set="' + t.id + '">' + t.icon + '<span>' + t.label + '</span></button>'
        ).join("") + '</div>' +
        '<div class="row">' +
        ["CUP", "USD"].map(c =>
          '<button type="button" class="chip' + (s.currencySymbol === c ? " active" : "") + '" style="flex:1;min-height:44px" data-cur-set="' + c + '">' +
          (c === "CUP" ? "CUP · Peso cubano" : "USD · Dólar") + '</button>'
        ).join("") + '</div></div>' +
        '<div class="card stack">' +
        '<h2 class="card-title">' + ICONS.backup + ' Copia de seguridad local</h2>' +
        '<p class="muted">Descarga un respaldo JSON completo con productos, fotos, movimientos y usuarios.</p>' +
        '<button type="button" class="btn btn-primary" id="set-backup-btn">' + ICONS.backup + '<span>Descargar respaldo JSON</span></button></div>' +
        '<div class="card stack">' +
        '<h2 class="card-title">' + ICONS.wifi + ' Sincronización en tiempo real</h2>' +
        '<p class="muted">Los cambios se guardan directo en el teléfono y se sincronizan al instante con los demás dispositivos WiFi local.</p>' +
        '<div><span data-live-pill class="live-pill' + (state.online ? "" : " offline") + '"><span class="live-dot' + (state.online ? "" : " offline") + '"></span>' + (state.online ? "En línea · tiempo real" : "Reconectando...") + '</span></div>' +
        '</div></div>';
    } else if (state.settingsSubTab === 1) {
      body = '<div class="card stack">' +
        '<div class="row-between wrap"><h2 class="card-title" style="margin:0">' + ICONS.users + ' Usuarios y perfiles</h2>' +
        '<div class="row"><button type="button" class="btn btn-outline btn-sm" id="usr-logout">' + ICONS.logout + '<span>Salir</span></button>' +
        '<button type="button" class="btn btn-primary btn-sm" id="usr-add">' + ICONS.plus + '<span>Dependiente</span></button></div></div>' +
        '<div class="stack" style="gap:8px">' +
        (d.users || []).map(u =>
          '<div class="list-item"><div class="row" style="gap:10px">' +
          '<span class="icon-box' + (u.role === "ADMIN" ? "" : " pos") + '">' + (u.role === "ADMIN" ? ICONS.admin : ICONS.posOut) + '</span>' +
          '<div><strong>' + esc(u.displayName) + '</strong> <span class="badge ' + (u.role === "ADMIN" ? "primary" : "sale") + '">' + (u.role === "ADMIN" ? "Admin" : "Dependiente") + '</span>' +
          (u.isActive ? '' : ' <span class="badge shrink">Desactivado</span>') +
          '<div class="tiny">@' + esc(u.username) + '</div></div></div>' +
          '<div class="row"><button type="button" class="btn btn-outline btn-sm" data-usr-edit="' + u.id + '">Editar</button>' +
          (u.id !== d.currentUser.id ? '<button type="button" class="btn btn-danger btn-sm" data-usr-del="' + u.id + '">Eliminar</button>' : '') +
          '</div></div>'
        ).join("") + '</div></div>';
    } else {
      body = '<div class="grid-2">' +
        '<div class="card stack"><h2 class="card-title">' + ICONS.store + ' Datos del negocio</h2>' +
        '<div class="field"><label>Nombre</label><input class="input" id="biz-name" value="' + esc(s.businessName) + '"/></div>' +
        '<div class="field"><label>Tipo de negocio</label><select class="select" id="biz-type">' + (d.businessTypes || []).map(t => '<option' + (s.businessType === t ? " selected" : "") + '>' + esc(t) + '</option>').join("") + '</select></div>' +
        '<div class="field"><label>Propietario</label><input class="input" id="biz-owner" value="' + esc(s.ownerName) + '"/></div>' +
        '<div class="field"><label>Teléfono</label><input class="input" id="biz-phone" value="' + esc(s.phone) + '"/></div>' +
        '<div class="field"><label>Dirección</label><input class="input" id="biz-addr" value="' + esc(s.address) + '"/></div>' +
        '<button type="button" class="btn btn-primary" id="biz-save">' + ICONS.check + '<span>Guardar cambios</span></button></div>' +
        '<div class="stack">' +
        '<div class="card stack"><h2 class="card-title">Categorías</h2>' +
        '<div class="row"><input class="input" id="cat-new" placeholder="Nueva categoría"/><button type="button" class="btn btn-primary btn-sm" id="cat-add">Agregar</button></div>' +
        '<div class="row wrap">' + (d.categories || []).map(c =>
          '<span class="badge primary" style="gap:6px;padding:6px 10px">' + esc(c.name) +
          ' <button type="button" data-cat-del="' + c.id + '" style="border:none;background:none;color:inherit;cursor:pointer;font-weight:900">✕</button></span>'
        ).join("") + '</div></div>' +
        '<div class="card stack"><h2 class="card-title">Unidades de medida</h2>' +
        '<div class="row"><input class="input" id="unit-new" placeholder="Ej. saco, galón"/><button type="button" class="btn btn-primary btn-sm" id="unit-add">Agregar</button></div>' +
        '<div class="row wrap">' + (d.units || []).map(u =>
          '<span class="badge" style="gap:6px;padding:6px 10px">' + esc(u.name) +
          ' <button type="button" data-unit-del="' + u.id + '" style="border:none;background:none;color:inherit;cursor:pointer;font-weight:900">✕</button></span>'
        ).join("") + '</div></div></div></div>';
    }

    return '<div class="page-wrap stack">' +
      '<div class="page-header"><div><h1 class="page-title">Ajustes</h1><p class="page-sub">Configuración sincronizada con Mercadito v10.0</p></div></div>' +
      '<div class="seg-row">' +
      ["Ajustes", "Usuarios", "Negocio"].map((lbl, idx) =>
        '<button type="button" class="seg-btn' + (state.settingsSubTab === idx ? " active" : "") + '" data-sub="' + idx + '">' +
        (state.settingsSubTab === idx ? ICONS.check : "") + '<span>' + lbl + '</span></button>'
      ).join("") + '</div>' + body + '</div>';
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
        const s = state.data.settings;
        const now = Date.now() + state.serverNowOffset;
        const extendsActive = !s.licenseIsPro && s.licenseExpiresAt && s.licenseExpiresAt > now;
        let useManual = false;
        openModal(
          '<h3 class="modal-title">' + ICONS.shield + ' Renovar licencia</h3>' +
          '<p class="muted">Solo el dueño de la aplicación puede renovar la licencia con la contraseña maestra.</p>' +
          '<div class="field"><label>Contraseña maestra de activación</label><input class="input" id="rn-pass" type="password"/></div>' +
          '<div class="row" style="gap:8px;margin-bottom:10px">' +
          '<button type="button" class="chip active" id="rn-mode-preset" style="flex:1;min-height:40px">Predefinido</button>' +
          '<button type="button" class="chip" id="rn-mode-manual" style="flex:1;min-height:40px">Añadir días</button></div>' +
          '<div id="rn-preset-wrap" class="field"><label>Nuevo plan</label><select class="select" id="rn-plan">' +
          plans.map(p => '<option value="' + esc(p.code) + '">' + esc(p.label) + '</option>').join("") + '</select></div>' +
          '<div id="rn-manual-wrap" class="field" style="display:none"><label>Cantidad de días (1 - 36500)</label>' +
          '<input class="input tabular" id="rn-days" type="number" min="1" max="36500" step="1" placeholder="Ej: 45"/>' +
          '<div class="tiny" id="rn-days-hint" style="margin-top:4px">' + (extendsActive ? "Se sumarán a la fecha de vencimiento actual." : "Comenzarán a contar desde ahora.") + '</div></div>' +
          '<div class="modal-actions"><button type="button" class="btn btn-outline" id="rn-cancel">Cancelar</button><button type="button" class="btn btn-primary" id="rn-ok">Renovar</button></div>',
          (r) => {
            const pBtn = r.querySelector("#rn-mode-preset");
            const mBtn = r.querySelector("#rn-mode-manual");
            const pWrap = r.querySelector("#rn-preset-wrap");
            const mWrap = r.querySelector("#rn-manual-wrap");
            const okBtn = r.querySelector("#rn-ok");
            const daysEl = r.querySelector("#rn-days");
            const hintEl = r.querySelector("#rn-days-hint");
            const syncMode = () => {
              pBtn.classList.toggle("active", !useManual);
              mBtn.classList.toggle("active", useManual);
              pWrap.style.display = useManual ? "none" : "block";
              mWrap.style.display = useManual ? "block" : "none";
              okBtn.textContent = useManual ? "Añadir días" : "Renovar";
            };
            pBtn.onclick = () => { useManual = false; syncMode(); };
            mBtn.onclick = () => { useManual = true; syncMode(); };
            daysEl.oninput = () => {
              const days = parseInt(daysEl.value, 10);
              if (days >= 1 && days <= 36500) {
                const base = extendsActive ? s.licenseExpiresAt : (Date.now() + state.serverNowOffset);
                const exp = new Date(base + days * 86400000);
                hintEl.textContent = (extendsActive ? "Se sumarán +" : "Activa por ") + days + " día(s) · Vence: " +
                  pad2(exp.getDate()) + "/" + pad2(exp.getMonth() + 1) + "/" + exp.getFullYear() + " " +
                  pad2(exp.getHours()) + ":" + pad2(exp.getMinutes());
              } else {
                hintEl.textContent = extendsActive ? "Se sumarán a la fecha de vencimiento actual." : "Comenzarán a contar desde ahora.";
              }
            };
            r.querySelector("#rn-cancel").onclick = closeModal;
            okBtn.onclick = async () => {
              const masterPassword = r.querySelector("#rn-pass").value;
              const payload = { masterPassword };
              if (useManual) {
                const days = parseInt(daysEl.value, 10);
                if (!days || days < 1 || days > 36500) { toast("Introduce días entre 1 y 36500.", true); return; }
                payload.customDays = days;
              } else {
                payload.plan = r.querySelector("#rn-plan").value;
              }
              try {
                const res = await api("/api/license/renew", { method: "POST", json: payload });
                closeModal(); toast(res.message); await refreshState(true);
              } catch (err) { toast(err.message, true); }
            };
          }
        );
      };
      document.getElementById("set-dev-btn").onclick = () => {
        openModal(
          '<h3 class="modal-title">' + ICONS.code + ' Acceso Desarrollador</h3>' +
          '<p class="muted">Introduce la contraseña maestra de activación de la aplicación para configurar Modo Tienda y Modo Restaurante.</p>' +
          '<div class="field"><label>Contraseña maestra de activación</label><input class="input" id="dev-pass" type="password"/></div>' +
          '<div class="modal-actions"><button type="button" class="btn btn-outline" id="dev-cancel">Cancelar</button><button type="button" class="btn btn-primary" id="dev-verify">Validar</button></div>',
          (r) => {
            r.querySelector("#dev-cancel").onclick = closeModal;
            r.querySelector("#dev-verify").onclick = async () => {
              const masterPassword = r.querySelector("#dev-pass").value;
              try {
                const res = await api("/api/developer/verify", { method: "POST", json: { masterPassword } });
                let storeOn = !!res.storeModeEnabled;
                let restOn = !!res.restaurantModeEnabled;
                openModal(
                  '<h3 class="modal-title">' + ICONS.code + ' Opciones de Desarrollador</h3>' +
                  '<p class="muted" style="margin-bottom:10px">Puedes activar Modo Tienda, Modo Restaurante o ambos a la vez. Se sincroniza al instante con la app.</p>' +
                  '<div class="stack" style="gap:10px;margin-bottom:14px">' +
                  '<div class="dev-mode-card' + (storeOn ? " on" : "") + '" id="dev-store-card" role="switch" aria-checked="' + storeOn + '">' +
                  '<span class="icon-box">' + ICONS.person + '</span>' +
                  '<div class="dev-mode-card-body"><div class="dev-mode-card-title">Modo Tienda <span class="badge primary">Clientes</span></div>' +
                  '<div class="dev-mode-card-desc">Atiende varios clientes a la vez abriendo una cuenta por cliente desde la caja.</div></div>' +
                  '<span class="dev-switch"></span></div>' +
                  '<div class="dev-mode-card' + (restOn ? " on" : "") + '" id="dev-rest-card" role="switch" aria-checked="' + restOn + '">' +
                  '<span class="icon-box">' + ICONS.restaurant + '</span>' +
                  '<div class="dev-mode-card-body"><div class="dev-mode-card-title">Modo Restaurante <span class="badge primary">Mesas</span></div>' +
                  '<div class="dev-mode-card-desc">Administra varias mesas simultáneas, consulta cuentas en cada momento, cancela o cobra.</div></div>' +
                  '<span class="dev-switch"></span></div></div>' +
                  '<div class="modal-actions"><button type="button" class="btn btn-outline" id="dev-s-cancel">Cancelar</button><button type="button" class="btn btn-primary" id="dev-s-save">' + ICONS.check + '<span>Guardar</span></button></div>',
                  (r2) => {
                    const sc = r2.querySelector("#dev-store-card");
                    const rc = r2.querySelector("#dev-rest-card");
                    sc.onclick = () => { storeOn = !storeOn; sc.classList.toggle("on", storeOn); sc.setAttribute("aria-checked", storeOn); };
                    rc.onclick = () => { restOn = !restOn; rc.classList.toggle("on", restOn); rc.setAttribute("aria-checked", restOn); };
                    r2.querySelector("#dev-s-cancel").onclick = closeModal;
                    r2.querySelector("#dev-s-save").onclick = async () => {
                      try {
                        const sr = await api("/api/developer/modes", {
                          method: "PUT",
                          json: { masterPassword, storeModeEnabled: storeOn, restaurantModeEnabled: restOn }
                        });
                        closeModal(); toast(sr.message || "Guardado."); await refreshState(true);
                      } catch (err) { toast(err.message, true); }
                    };
                  }
                );
              } catch (err) { toast(err.message, true); }
            };
          }
        );
      };
    } else if (state.settingsSubTab === 1) {
      document.getElementById("usr-logout").onclick = confirmLogout;
      document.getElementById("usr-add").onclick = () => {
        openModal(
          '<h3 class="modal-title">' + ICONS.users + ' Nuevo dependiente</h3>' +
          '<div class="field"><label>Usuario (sin espacios)</label><input class="input" id="nu-user"/></div>' +
          '<div class="field"><label>Nombre visible</label><input class="input" id="nu-name"/></div>' +
          '<div class="field"><label>Contraseña</label><input class="input" id="nu-pass" type="password"/></div>' +
          '<div class="modal-actions"><button type="button" class="btn btn-outline" id="nu-cancel">Cancelar</button><button type="button" class="btn btn-primary" id="nu-ok">Crear</button></div>',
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
          '<h3 class="modal-title">' + ICONS.edit + ' Editar ' + esc(u.displayName) + '</h3>' +
          '<div class="field"><label>Nombre visible</label><input class="input" id="eu-name" value="' + esc(u.displayName) + '"/></div>' +
          '<div class="field"><label>Nueva contraseña (opcional)</label><input class="input" id="eu-pass" type="password"/></div>' +
          '<label class="row" style="gap:8px;margin-bottom:8px"><input type="checkbox" id="eu-active"' + (u.isActive ? " checked" : "") + '/> Perfil activo</label>' +
          '<div class="modal-actions"><button type="button" class="btn btn-outline" id="eu-cancel">Cancelar</button><button type="button" class="btn btn-primary" id="eu-ok">Guardar</button></div>',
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
