"use strict";

const fs = require("fs");
const path = require("path");
const crypto = require("crypto");
const initSqlJs = require("sql.js");

const MARKET_CATALOG = {
  categories: ["Frutas", "Verduras", "Lácteos", "Abarrotes", "Carnes", "Panadería", "Bebidas", "Limpieza", "Otros"],
  units: ["kg", "lb", "L", "Oz", "pza", "caja", "lata", "botella", "bolsa", "paq", "manojo", "docena"],
  shrinkageReasons: [
    "Caducado / Vencido",
    "Dañado / Golpeado",
    "Podrido / Mal estado",
    "Robo / Faltante",
    "Muestra / Degustación",
    "Consumo interno",
    "Error de pesaje",
    "Otro"
  ],
  reduceReasons: [
    "Ajuste de inventario",
    "Devolución a proveedor",
    "Traslado a otro puesto",
    "Regalo / Cortesía",
    "Otro"
  ],
  currencies: ["CUP", "USD"],
  businessTypes: [
    "Mercado / Agro",
    "Bodega / Tienda",
    "Cafetería / Bar",
    "Mini-mercado",
    "Panadería",
    "Ferretería",
    "Otro"
  ]
};

const LICENSE_PLANS = [
  { code: "1h", name: "HOUR_1", label: "1 hora", shortLabel: "1h", durationMillis: 1 * 3600e3, isPro: false },
  { code: "5h", name: "HOUR_5", label: "5 horas", shortLabel: "5h", durationMillis: 5 * 3600e3, isPro: false },
  { code: "12h", name: "HOUR_12", label: "12 horas", shortLabel: "12h", durationMillis: 12 * 3600e3, isPro: false },
  { code: "24h", name: "HOUR_24", label: "24 horas (1 día)", shortLabel: "1 día", durationMillis: 24 * 3600e3, isPro: false },
  { code: "15d", name: "DAYS_15", label: "15 días", shortLabel: "15 días", durationMillis: 15 * 86400e3, isPro: false },
  { code: "1m", name: "MONTH_1", label: "1 mes", shortLabel: "1 mes", durationMillis: 30 * 86400e3, isPro: false },
  { code: "3m", name: "MONTHS_3", label: "3 meses", shortLabel: "3 meses", durationMillis: 90 * 86400e3, isPro: false },
  { code: "6m", name: "MONTHS_6", label: "6 meses", shortLabel: "6 meses", durationMillis: 180 * 86400e3, isPro: false },
  { code: "1y", name: "YEAR_1", label: "1 año", shortLabel: "1 año", durationMillis: 365 * 86400e3, isPro: false },
  { code: "pro", name: "PRO", label: "Licencia Pro (sin caducidad)", shortLabel: "Pro", durationMillis: null, isPro: true }
];

const MOVEMENT_META = {
  SALE: { label: "Venta", badge: "VENTA", isOutgoing: true },
  RESTOCK: { label: "Entrada / Surtido", badge: "ENTRADA", isOutgoing: false },
  ADJUSTMENT_OUT: { label: "Rebaja manual", badge: "REBAJA", isOutgoing: true },
  SHRINKAGE: { label: "Merma", badge: "MERMA", isOutgoing: true },
  ADJUSTMENT_IN: { label: "Ajuste positivo", badge: "AJUSTE +", isOutgoing: false }
};

const PAYMENT_META = {
  CASH: { label: "Efectivo", shortLabel: "Efectivo" },
  TRANSFER: { label: "Transferencia", shortLabel: "Transf." },
  MIXED: { label: "Mixto", shortLabel: "Mixto" }
};

function todayDateKey(ts = Date.now()) {
  const d = new Date(ts);
  const y = d.getFullYear();
  const m = String(d.getMonth() + 1).padStart(2, "0");
  const day = String(d.getDate()).padStart(2, "0");
  return `${y}-${m}-${day}`;
}

function millisFromDateKey(key) {
  const [y, m, d] = String(key || "").split("-").map(Number);
  if (!y || !m || !d) return new Date().setHours(0, 0, 0, 0);
  return new Date(y, m - 1, d, 0, 0, 0, 0).getTime();
}

function lastNDates(endKey, n = 7) {
  const base = millisFromDateKey(endKey);
  const out = [];
  for (let i = n - 1; i >= 0; i--) {
    out.push(todayDateKey(base - i * 86400e3));
  }
  return out;
}

function dateKeyToShortDay(key) {
  const labels = ["Dom", "Lun", "Mar", "Mié", "Jue", "Vie", "Sáb"];
  const d = new Date(millisFromDateKey(key));
  return `${labels[d.getDay()]} ${String(d.getDate()).padStart(2, "0")}`;
}

function atomicWriteFile(filePath, data) {
  const tmp = `${filePath}.tmp`;
  fs.writeFileSync(tmp, data);
  fs.renameSync(tmp, filePath);
}

function hashPassword(raw) {
  const salt = crypto.randomBytes(16).toString("hex");
  const hash = crypto.scryptSync(String(raw || ""), salt, 64).toString("hex");
  return `scrypt:${salt}:${hash}`;
}

function verifyPasswordHash(raw, stored) {
  if (!stored || typeof raw !== "string") return false;
  if (stored.startsWith("scrypt:")) {
    const [, salt, hex] = stored.split(":");
    if (!salt || !hex) return false;
    const derived = crypto.scryptSync(raw, salt, 64);
    const expected = Buffer.from(hex, "hex");
    return derived.length === expected.length && crypto.timingSafeEqual(derived, expected);
  }
  const actual = Buffer.from(crypto.createHash("sha256").update(raw, "utf8").digest("hex"), "utf8");
  const expected = Buffer.from(String(stored).trim().toLowerCase(), "utf8");
  return actual.length === expected.length && crypto.timingSafeEqual(actual, expected);
}

function findLicensePlan(raw) {
  const key = String(raw || "").trim().toLowerCase();
  return LICENSE_PLANS.find((p) => p.code.toLowerCase() === key || p.name.toLowerCase() === key) || LICENSE_PLANS[LICENSE_PLANS.length - 1];
}

function defaultSettings() {
  return {
    businessName: "Mi Mercado",
    businessType: "Mercado / Agro",
    ownerName: "",
    phone: "",
    address: "",
    currencySymbol: "CUP",
    themeMode: "SYSTEM",
    isInitialSetupDone: true,
    licensePlanName: "PRO",
    licenseActivatedAt: Date.now(),
    licenseExpiresAt: null,
    licenseLastSeenAt: Date.now(),
    licenseCustomLabel: "",
    storeModeEnabled: false,
    restaurantModeEnabled: false,
    businessUpdatedAt: Date.now()
  };
}

class MercaditoDb {
  static async create({ userDataDir, appDir }) {
    fs.mkdirSync(userDataDir, { recursive: true });
    const photosDir = path.join(userDataDir, "product_photos");
    fs.mkdirSync(photosDir, { recursive: true });

    const wasmPath = require.resolve("sql.js/dist/sql-wasm.wasm");
    const wasmBinary = fs.readFileSync(wasmPath);
    const SQL = await initSqlJs({ wasmBinary });

    const dbPath = path.join(userDataDir, "mercadito_local.db");
    const db = fs.existsSync(dbPath)
      ? new SQL.Database(fs.readFileSync(dbPath))
      : new SQL.Database();

    const masterHash = MercaditoDb.loadMasterHash(appDir);
    const instance = new MercaditoDb({ db, dbPath, userDataDir, photosDir, masterHash });
    instance.initSchemaAndSeed();
    return instance;
  }

  static loadMasterHash(appDir) {
    if (process.env.MERCADITO_ADMIN_PASSWORD_SHA256) {
      return process.env.MERCADITO_ADMIN_PASSWORD_SHA256.trim().toLowerCase();
    }
    try {
      const cfgPath = path.join(appDir, "master-config.json");
      if (fs.existsSync(cfgPath)) {
        const parsed = JSON.parse(fs.readFileSync(cfgPath, "utf8"));
        if (parsed.masterPasswordSha256) {
          return String(parsed.masterPasswordSha256).trim().toLowerCase();
        }
      }
    } catch (_) {}
    return "";
  }

  constructor({ db, dbPath, userDataDir, photosDir, masterHash }) {
    this.db = db;
    this.dbPath = dbPath;
    this.userDataDir = userDataDir;
    this.photosDir = photosDir;
    this.settingsPath = path.join(userDataDir, "settings.json");
    this.accountsPath = path.join(userDataDir, "pos_accounts.json");
    this.masterHash = masterHash;
    this.dataVersion = 1;
    this.settings = this._loadJson(this.settingsPath, defaultSettings());
    this.posAccounts = this._loadJson(this.accountsPath, []);
  }

  _loadJson(filePath, fallback) {
    try {
      if (fs.existsSync(filePath)) return JSON.parse(fs.readFileSync(filePath, "utf8"));
    } catch (_) {}
    return fallback;
  }

  bumpVersion() {
    this.dataVersion += 1;
    return this.dataVersion;
  }

  persistDb() {
    const bytes = this.db.export();
    atomicWriteFile(this.dbPath, Buffer.from(bytes));
  }

  persistSettings() {
    atomicWriteFile(this.settingsPath, JSON.stringify(this.settings, null, 2));
  }

  persistAccounts() {
    atomicWriteFile(this.accountsPath, JSON.stringify(this.posAccounts, null, 2));
  }

  persistAll() {
    this.persistDb();
    this.persistSettings();
    this.persistAccounts();
  }

  queryAll(sql, params = []) {
    const stmt = this.db.prepare(sql);
    try {
      if (params.length) stmt.bind(params);
      const rows = [];
      while (stmt.step()) rows.push(stmt.getAsObject());
      return rows;
    } finally {
      stmt.free();
    }
  }

  queryOne(sql, params = []) {
    const rows = this.queryAll(sql, params);
    return rows.length ? rows[0] : null;
  }

  run(sql, params = []) {
    const stmt = this.db.prepare(sql);
    try {
      if (params.length) stmt.bind(params);
      stmt.step();
    } finally {
      stmt.free();
    }
    const row = this.queryOne("SELECT last_insert_rowid() AS id");
    return row ? Number(row.id) : 0;
  }

  initSchemaAndSeed() {
    this.db.run("PRAGMA foreign_keys = ON;");
    this.db.run(`
      CREATE TABLE IF NOT EXISTS sync_tombstones (
        syncKey TEXT PRIMARY KEY,
        entityType TEXT NOT NULL,
        deletedAt INTEGER NOT NULL
      );
      CREATE TABLE IF NOT EXISTS categories (
        id INTEGER PRIMARY KEY AUTOINCREMENT,
        name TEXT NOT NULL UNIQUE
      );
      CREATE TABLE IF NOT EXISTS units (
        id INTEGER PRIMARY KEY AUTOINCREMENT,
        name TEXT NOT NULL UNIQUE
      );
      CREATE TABLE IF NOT EXISTS products (
        id INTEGER PRIMARY KEY AUTOINCREMENT,
        name TEXT NOT NULL,
        category TEXT NOT NULL,
        unit TEXT NOT NULL,
        costPrice REAL NOT NULL,
        salePrice REAL NOT NULL,
        stock REAL NOT NULL,
        minStock REAL NOT NULL,
        notes TEXT NOT NULL DEFAULT '',
        createdAt INTEGER NOT NULL,
        updatedAt INTEGER NOT NULL,
        imageFileName TEXT NOT NULL DEFAULT '',
        imageUpdatedAt INTEGER NOT NULL DEFAULT 0,
        syncKey TEXT NOT NULL DEFAULT ''
      );
      CREATE TABLE IF NOT EXISTS movements (
        id INTEGER PRIMARY KEY AUTOINCREMENT,
        productId INTEGER NULL REFERENCES products(id) ON DELETE SET NULL,
        productName TEXT NOT NULL,
        category TEXT NOT NULL,
        unit TEXT NOT NULL,
        type TEXT NOT NULL,
        quantity REAL NOT NULL,
        unitCost REAL NOT NULL,
        unitPrice REAL NOT NULL,
        totalAmount REAL NOT NULL,
        profit REAL NOT NULL,
        reason TEXT NOT NULL DEFAULT '',
        dateKey TEXT NOT NULL,
        timestamp INTEGER NOT NULL,
        performedBy TEXT NOT NULL DEFAULT '',
        paymentMethod TEXT NOT NULL DEFAULT 'CASH',
        cashAmount REAL NOT NULL DEFAULT 0,
        transferAmount REAL NOT NULL DEFAULT 0,
        tenderedAmount REAL NULL,
        changeAmount REAL NOT NULL DEFAULT 0
      );
      CREATE TABLE IF NOT EXISTS users (
        id INTEGER PRIMARY KEY AUTOINCREMENT,
        username TEXT NOT NULL UNIQUE,
        displayName TEXT NOT NULL,
        role TEXT NOT NULL,
        passwordHash TEXT NOT NULL,
        isActive INTEGER NOT NULL DEFAULT 1,
        createdAt INTEGER NOT NULL,
        updatedAt INTEGER NOT NULL
      );
      CREATE TABLE IF NOT EXISTS cash_closures (
        id INTEGER PRIMARY KEY AUTOINCREMENT,
        dateKey TEXT NOT NULL,
        startedAt INTEGER NOT NULL,
        closedAt INTEGER NOT NULL,
        closedByUserId INTEGER NULL,
        closedByName TEXT NOT NULL,
        openingCash REAL NOT NULL,
        totalSales REAL NOT NULL,
        totalCost REAL NOT NULL,
        totalShrinkage REAL NOT NULL,
        netProfit REAL NOT NULL,
        saleTicketsCount INTEGER NOT NULL,
        saleItemsCount INTEGER NOT NULL,
        unitsSold REAL NOT NULL,
        expectedCash REAL NOT NULL,
        countedCash REAL NULL,
        difference REAL NOT NULL,
        breakdownJson TEXT NOT NULL,
        note TEXT NOT NULL DEFAULT ''
      );
      CREATE TABLE IF NOT EXISTS cash_register_sessions (
        id INTEGER PRIMARY KEY AUTOINCREMENT,
        dateKey TEXT NOT NULL,
        openedAt INTEGER NOT NULL,
        openedByUserId INTEGER NULL,
        openedByName TEXT NOT NULL,
        openedByRole TEXT NOT NULL,
        openingCash REAL NOT NULL,
        openingNote TEXT NOT NULL DEFAULT '',
        isOpen INTEGER NOT NULL DEFAULT 1,
        closedAt INTEGER NULL,
        closedByUserId INTEGER NULL,
        closedByName TEXT NOT NULL DEFAULT '',
        closedByRole TEXT NULL,
        closureId INTEGER NULL,
        totalSales REAL NOT NULL DEFAULT 0,
        expectedCash REAL NOT NULL DEFAULT 0,
        countedCash REAL NULL,
        difference REAL NOT NULL DEFAULT 0,
        closingNote TEXT NOT NULL DEFAULT ''
      );
      CREATE INDEX IF NOT EXISTS idx_movements_productId ON movements(productId);
      CREATE INDEX IF NOT EXISTS idx_movements_dateKey ON movements(dateKey);
      CREATE INDEX IF NOT EXISTS idx_movements_timestamp ON movements(timestamp);
      CREATE INDEX IF NOT EXISTS idx_closures_dateKey ON cash_closures(dateKey);
      CREATE INDEX IF NOT EXISTS idx_sessions_isOpen ON cash_register_sessions(isOpen);
    `);

    const catCount = this.queryOne("SELECT COUNT(*) AS c FROM categories").c;
    if (catCount === 0) {
      MARKET_CATALOG.categories.forEach((name) => {
        this.run("INSERT OR IGNORE INTO categories (name) VALUES (?)", [name]);
      });
    }
    const unitCount = this.queryOne("SELECT COUNT(*) AS c FROM units").c;
    if (unitCount === 0) {
      MARKET_CATALOG.units.forEach((name) => {
        this.run("INSERT OR IGNORE INTO units (name) VALUES (?)", [name]);
      });
    }
    const userCount = this.queryOne("SELECT COUNT(*) AS c FROM users").c;
    if (userCount === 0) {
      const now = Date.now();
      const initialPass = process.env.MERCADITO_INITIAL_ADMIN_PASS || "admin123";
      this.run(
        "INSERT INTO users (username, displayName, role, passwordHash, isActive, createdAt, updatedAt) VALUES (?, ?, ?, ?, 1, ?, ?)",
        ["admin", "Administrador", "ADMIN", hashPassword(initialPass), now, now]
      );
    }
    this.persistAll();
  }

  verifyMasterPassword(raw) {
    if (!raw || !this.masterHash || this.masterHash.length !== 64) return false;
    const digest = crypto.createHash("sha256").update(String(raw), "utf8").digest("hex").toLowerCase();
    const a = Buffer.from(digest, "utf8");
    const b = Buffer.from(this.masterHash, "utf8");
    return a.length === b.length && crypto.timingSafeEqual(a, b);
  }

  authenticate(username, password) {
    const cleanUser = String(username || "").trim().toLowerCase();
    const user = this.queryOne("SELECT * FROM users WHERE LOWER(username) = ?", [cleanUser]);
    if (!user) return { ok: false, error: "Usuario o contraseña incorrectos." };
    if (!user.isActive) return { ok: false, error: "Este usuario está desactivado." };
    if (!verifyPasswordHash(String(password || ""), user.passwordHash)) {
      return { ok: false, error: "Usuario o contraseña incorrectos." };
    }
    return {
      ok: true,
      user: {
        id: Number(user.id),
        username: user.username,
        displayName: user.displayName,
        role: user.role,
        isActive: Boolean(user.isActive)
      }
    };
  }

  getActiveUserById(id) {
    const u = this.queryOne("SELECT * FROM users WHERE id = ? AND isActive = 1", [Number(id)]);
    if (!u) return null;
    return { id: Number(u.id), username: u.username, displayName: u.displayName, role: u.role, isActive: Boolean(u.isActive) };
  }

  serializeSettings(now = Date.now()) {
    const s = this.settings;
    const plan = findLicensePlan(s.licensePlanName);
    const effectiveNow = Math.max(now, Number(s.licenseLastSeenAt || 0));
    const expiresAt = plan.isPro || !s.licenseExpiresAt ? null : Number(s.licenseExpiresAt);
    const remaining = expiresAt == null ? null : Math.max(0, expiresAt - effectiveNow);
    return {
      businessName: s.businessName,
      businessType: s.businessType,
      ownerName: s.ownerName,
      phone: s.phone,
      address: s.address,
      currencySymbol: s.currencySymbol,
      themeMode: s.themeMode,
      licensePlanCode: plan.code,
      licensePlanLabel: s.licenseCustomLabel || plan.label,
      licenseCustomLabel: s.licenseCustomLabel || "",
      licenseIsPro: plan.isPro || expiresAt == null,
      licenseExpiresAt: expiresAt,
      licenseRemainingMillis: remaining,
      storeModeEnabled: Boolean(s.storeModeEnabled),
      restaurantModeEnabled: Boolean(s.restaurantModeEnabled)
    };
  }

  serializeProduct(p, includeCost) {
    const costPrice = Number(p.costPrice);
    const salePrice = Number(p.salePrice);
    const stock = Number(p.stock);
    const minStock = Number(p.minStock);
    const obj = {
      id: Number(p.id),
      name: p.name,
      category: p.category,
      unit: p.unit,
      salePrice,
      stock,
      minStock,
      notes: p.notes || "",
      imageFileName: p.imageFileName || "",
      isLowStock: stock <= minStock,
      isOutOfStock: stock <= 0
    };
    if (includeCost) {
      obj.costPrice = costPrice;
      obj.unitProfit = salePrice - costPrice;
      obj.marginPercent = salePrice > 0 ? ((salePrice - costPrice) / salePrice) * 100 : 0;
      obj.stockCostValue = stock * costPrice;
      obj.stockSaleValue = stock * salePrice;
    }
    return obj;
  }

  serializeMovement(m) {
    const meta = MOVEMENT_META[m.type] || { label: m.type, badge: m.type, isOutgoing: false };
    const pm = PAYMENT_META[m.paymentMethod] || PAYMENT_META.CASH;
    return {
      id: Number(m.id),
      productId: m.productId == null ? null : Number(m.productId),
      productName: m.productName,
      category: m.category,
      unit: m.unit,
      type: m.type,
      typeLabel: meta.label,
      typeBadge: meta.badge,
      isOutgoing: meta.isOutgoing,
      quantity: Number(m.quantity),
      unitCost: Number(m.unitCost),
      unitPrice: Number(m.unitPrice),
      totalAmount: Number(m.totalAmount),
      profit: Number(m.profit),
      reason: m.reason || "",
      dateKey: m.dateKey,
      timestamp: Number(m.timestamp),
      performedBy: m.performedBy || "",
      paymentMethod: m.paymentMethod || "CASH",
      paymentMethodLabel: pm.label,
      cashAmount: Number(m.cashAmount || 0),
      transferAmount: Number(m.transferAmount || 0)
    };
  }

  serializeSession(s) {
    return {
      id: Number(s.id),
      dateKey: s.dateKey,
      openedAt: Number(s.openedAt),
      openedByName: s.openedByName,
      openedByRole: s.openedByRole,
      openingCash: Number(s.openingCash),
      openingNote: s.openingNote || "",
      isOpen: Boolean(s.isOpen),
      closedAt: s.closedAt == null ? null : Number(s.closedAt),
      closedByName: s.closedByName || "",
      totalSales: Number(s.totalSales || 0),
      expectedCash: Number(s.expectedCash || 0),
      countedCash: s.countedCash == null ? null : Number(s.countedCash),
      difference: Number(s.difference || 0),
      closingNote: s.closingNote || ""
    };
  }

  serializeClosure(c) {
    let lines = [];
    try {
      lines = JSON.parse(c.breakdownJson || "[]");
    } catch (_) {}
    return {
      id: Number(c.id),
      dateKey: c.dateKey,
      startedAt: Number(c.startedAt),
      closedAt: Number(c.closedAt),
      closedByName: c.closedByName,
      openingCash: Number(c.openingCash),
      totalSales: Number(c.totalSales),
      totalCost: Number(c.totalCost),
      totalShrinkage: Number(c.totalShrinkage),
      netProfit: Number(c.netProfit),
      saleTicketsCount: Number(c.saleTicketsCount),
      saleItemsCount: Number(c.saleItemsCount),
      unitsSold: Number(c.unitsSold),
      expectedCash: Number(c.expectedCash),
      countedCash: c.countedCash == null ? null : Number(c.countedCash),
      difference: Number(c.difference),
      note: c.note || "",
      productBreakdown: lines
    };
  }

  serializePosAccounts(productsById) {
    return this.posAccounts.map((acc) => {
      const entries = Object.entries(acc.items || {});
      const items = entries.map(([pidStr, qtyRaw]) => {
        const pid = Number(pidStr);
        const qty = Number(qtyRaw);
        const prod = productsById.get(pid);
        const salePrice = prod ? Number(prod.salePrice) : 0;
        return {
          productId: pid,
          quantity: qty,
          name: prod ? prod.name : `Producto #${pid}`,
          unit: prod ? prod.unit : "u.",
          salePrice,
          lineTotal: salePrice * qty
        };
      });
      const subtotal = items.reduce((sum, it) => sum + it.lineTotal, 0);
      const discount = Math.min(Math.max(0, Number(acc.discount || 0)), subtotal);
      const total = Math.max(0, subtotal - discount);
      const totalUnits = items.reduce((sum, it) => sum + it.quantity, 0);
      return {
        id: acc.id,
        kind: acc.kind,
        number: acc.number,
        name: acc.name,
        items,
        itemCount: items.length,
        totalUnits,
        discount,
        subtotal,
        total,
        note: acc.note || "",
        paymentMethod: acc.paymentMethod || "CASH",
        splitTransferInput: acc.splitTransferInput || "",
        splitCashInput: acc.splitCashInput || "",
        createdAt: Number(acc.createdAt || Date.now()),
        updatedAt: Number(acc.updatedAt || Date.now())
      };
    });
  }

  buildSummary(dateKey, movs) {
    let sales = 0, cogs = 0, shrink = 0, shrinkUnits = 0, restock = 0;
    let saleCount = 0, shrinkCount = 0, cash = 0, transfer = 0;
    for (const m of movs) {
      if (m.type === "SALE") {
        sales += Number(m.totalAmount);
        cogs += Number(m.quantity) * Number(m.unitCost);
        saleCount++;
        const hasSplit = Number(m.cashAmount) > 0 || Number(m.transferAmount) > 0;
        cash += hasSplit ? Number(m.cashAmount) : Number(m.totalAmount);
        transfer += Number(m.transferAmount);
      } else if (m.type === "SHRINKAGE") {
        shrink += Number(m.totalAmount);
        shrinkUnits += Number(m.quantity);
        shrinkCount++;
      } else if (m.type === "RESTOCK") {
        restock += Number(m.totalAmount);
      }
    }
    const gross = sales - cogs;
    const net = gross - shrink;
    return {
      dateKey,
      salesRevenue: sales,
      costOfGoodsSold: cogs,
      grossProfit: gross,
      shrinkageCost: shrink,
      shrinkageUnits: shrinkUnits,
      netProfit: net,
      restockCost: restock,
      saleCount,
      shrinkageCount: shrinkCount,
      movementCount: movs.length,
      cashSales: cash,
      transferSales: transfer,
      profitMarginPercent: sales > 0 ? (net / sales) * 100 : 0
    };
  }

  buildShiftPreview(todayKey, activeSession, allMovs, closures) {
    const todayClosures = closures.filter((c) => c.dateKey === todayKey);
    const lastClosureAt = todayClosures.length ? Math.max(...todayClosures.map((c) => Number(c.closedAt))) : null;
    const startedAt = activeSession ? Number(activeSession.openedAt) : (lastClosureAt || millisFromDateKey(todayKey));
    const windowMovs = activeSession
      ? allMovs.filter((m) => Number(m.timestamp) >= Number(activeSession.openedAt))
      : lastClosureAt
        ? allMovs.filter((m) => m.dateKey === todayKey && Number(m.timestamp) > lastClosureAt)
        : allMovs.filter((m) => m.dateKey === todayKey);
    const sales = windowMovs.filter((m) => m.type === "SALE");
    const shrink = windowMovs.filter((m) => m.type === "SHRINKAGE");
    const totalSales = sales.reduce((s, m) => s + Number(m.totalAmount), 0);
    const cashSales = sales.reduce((s, m) => {
      const hasSplit = Number(m.cashAmount) > 0 || Number(m.transferAmount) > 0;
      return s + (hasSplit ? Number(m.cashAmount) : Number(m.totalAmount));
    }, 0);
    const transferSales = sales.reduce((s, m) => s + Number(m.transferAmount), 0);
    const openingCash = activeSession ? Number(activeSession.openingCash) : 0;
    const ticketCount = new Set(sales.map((m) => Number(m.timestamp))).size;
    return {
      startedAt,
      openingCash,
      totalSales,
      cashSales,
      transferSales,
      expectedCash: openingCash + cashSales,
      saleTicketsCount: ticketCount,
      saleItemsCount: sales.length,
      unitsSold: sales.reduce((s, m) => s + Number(m.quantity), 0),
      totalShrinkage: shrink.reduce((s, m) => s + Number(m.totalAmount), 0)
    };
  }

  exportBackupJson() {
    const photos = {};
    if (fs.existsSync(this.photosDir)) {
      for (const f of fs.readdirSync(this.photosDir)) {
        if (!/\.(jpg|jpeg|png)$/i.test(f)) continue;
        const buf = fs.readFileSync(path.join(this.photosDir, f));
        photos[f] = buf.toString("base64");
      }
    }
    return JSON.stringify({
      format: "mercadito_local_backup",
      schemaVersion: 4,
      exportedAt: Date.now(),
      settings: this.settings,
      categories: this.queryAll("SELECT * FROM categories ORDER BY name ASC"),
      units: this.queryAll("SELECT * FROM units ORDER BY name ASC"),
      products: this.queryAll("SELECT * FROM products ORDER BY name ASC"),
      movements: this.queryAll("SELECT * FROM movements ORDER BY timestamp ASC"),
      users: this.queryAll("SELECT * FROM users ORDER BY id ASC"),
      cashClosures: this.queryAll("SELECT * FROM cash_closures ORDER BY closedAt ASC"),
      cashRegisterSessions: this.queryAll("SELECT * FROM cash_register_sessions ORDER BY openedAt ASC"),
      tombstones: this.queryAll("SELECT * FROM sync_tombstones"),
      productPhotos: photos
    }, null, 2);
  }
}

module.exports = {
  MercaditoDb,
  MARKET_CATALOG,
  LICENSE_PLANS,
  PAYMENT_META,
  todayDateKey,
  millisFromDateKey,
  lastNDates,
  dateKeyToShortDay,
  hashPassword,
  findLicensePlan
};
