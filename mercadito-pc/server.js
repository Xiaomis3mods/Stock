"use strict";

const http = require("http");
const fs = require("fs");
const path = require("path");
const crypto = require("crypto");
const {
  MARKET_CATALOG,
  LICENSE_PLANS,
  PAYMENT_META,
  todayDateKey,
  millisFromDateKey,
  lastNDates,
  dateKeyToShortDay,
  hashPassword,
  findLicensePlan
} = require("./db");

const PHOTO_COOKIE_NAME = "mercadito_photo";
const MIME = {
  ".html": "text/html; charset=utf-8",
  ".css": "text/css; charset=utf-8",
  ".js": "application/javascript; charset=utf-8",
  ".json": "application/json; charset=utf-8",
  ".webmanifest": "application/manifest+json; charset=utf-8",
  ".png": "image/png",
  ".jpg": "image/jpeg",
  ".jpeg": "image/jpeg",
  ".svg": "image/svg+xml",
  ".ico": "image/x-icon"
};

function sendJson(res, status, obj, extraHeaders = {}) {
  const body = Buffer.from(JSON.stringify(obj), "utf8");
  res.writeHead(status, {
    "Content-Type": "application/json; charset=utf-8",
    "Content-Length": body.length,
    "Cache-Control": "no-store",
    ...extraHeaders
  });
  res.end(body);
}

function sendError(res, status, message) {
  sendJson(res, status, { error: message });
}

function readBodyJson(req, limitBytes = 8 * 1024 * 1024) {
  return new Promise((resolve, reject) => {
    const chunks = [];
    let total = 0;
    req.on("data", (chunk) => {
      total += chunk.length;
      if (total > limitBytes) {
        req.destroy();
        reject(new Error("Payload demasiado grande."));
        return;
      }
      chunks.push(chunk);
    });
    req.on("end", () => {
      try {
        const text = Buffer.concat(chunks).toString("utf8").trim();
        resolve(text ? JSON.parse(text) : {});
      } catch (_) {
        reject(new Error("Datos inválidos."));
      }
    });
    req.on("error", reject);
  });
}

function parseCookies(req) {
  const header = req.headers.cookie || "";
  const out = {};
  header.split(";").forEach((part) => {
    const idx = part.indexOf("=");
    if (idx > 0) {
      out[part.slice(0, idx).trim()] = decodeURIComponent(part.slice(idx + 1).trim());
    }
  });
  return out;
}

function extractToken(req) {
  const auth = req.headers.authorization || "";
  if (auth.toLowerCase().startsWith("bearer ")) return auth.slice(7).trim();
  return null;
}

function saveBase64Photo(photosDir, raw) {
  const clean = String(raw || "").includes(",") ? String(raw).split(",").slice(1).join(",") : String(raw || "");
  const buf = Buffer.from(clean.trim(), "base64");
  if (!buf.length || buf.length > 4 * 1024 * 1024) {
    throw new Error("La imagen debe pesar menos de 4 MB.");
  }
  const isPng = buf[0] === 0x89 && buf[1] === 0x50 && buf[2] === 0x4e && buf[3] === 0x47;
  const isJpg = buf[0] === 0xff && buf[1] === 0xd8 && buf[2] === 0xff;
  if (!isPng && !isJpg) {
    throw new Error("Solo se admiten imágenes JPG o PNG.");
  }
  const ext = isPng ? ".png" : ".jpg";
  const fileName = `prod_${crypto.randomUUID().replace(/-/g, "").slice(0, 12)}${ext}`;
  fs.writeFileSync(path.join(photosDir, fileName), buf);
  return fileName;
}

function removePhotoFile(photosDir, fileName) {
  if (!fileName) return;
  const safe = path.basename(String(fileName));
  const full = path.join(photosDir, safe);
  try {
    if (fs.existsSync(full)) fs.unlinkSync(full);
  } catch (_) {}
}

function isUniqueConstraintError(err) {
  return String(err && err.message || "").toUpperCase().includes("UNIQUE");
}

function startLocalServer({ db, webDir, port = 8080 }) {
  const sessions = new Map();
  const resolvedWebDir = path.resolve(webDir);

  function findSession(token) {
    if (!token) return null;
    const s = sessions.get(token);
    if (!s) return null;
    if (Date.now() - s.createdAt > 7 * 86400e3) {
      sessions.delete(token);
      return null;
    }
    return s;
  }

  function buildFullState(liveUser, requestedDate) {
    const now = Date.now();
    const todayKey = todayDateKey(now);
    const isAdmin = liveUser.role === "ADMIN";
    const categories = db.queryAll("SELECT id, name FROM categories ORDER BY name COLLATE NOCASE ASC");
    const units = db.queryAll("SELECT id, name FROM units ORDER BY name COLLATE NOCASE ASC");
    const productsRaw = db.queryAll("SELECT * FROM products ORDER BY name COLLATE NOCASE ASC");
    const productsById = new Map(productsRaw.map((p) => [Number(p.id), p]));
    const sessionsList = db.queryAll("SELECT * FROM cash_register_sessions ORDER BY openedAt DESC");
    const activeSession = sessionsList.find((s) => Boolean(s.isOpen)) || null;
    const movements = db.queryAll("SELECT * FROM movements ORDER BY timestamp DESC");
    const closures = db.queryAll("SELECT * FROM cash_closures ORDER BY closedAt DESC");

    const root = {
      unchanged: false,
      version: db.dataVersion,
      nowMillis: now,
      todayKey,
      selectedDateKey: requestedDate,
      currentUser: {
        id: liveUser.id,
        username: liveUser.username,
        displayName: liveUser.displayName,
        role: liveUser.role
      },
      settings: db.serializeSettings(now),
      categories: categories.map((c) => ({ id: Number(c.id), name: c.name })),
      units: units.map((u) => ({ id: Number(u.id), name: u.name })),
      products: productsRaw.map((p) => db.serializeProduct(p, isAdmin)),
      posAccounts: db.serializePosAccounts(productsById),
      activeCashSession: activeSession ? db.serializeSession(activeSession) : null,
      shiftPreview: db.buildShiftPreview(todayKey, activeSession, movements, closures),
      licensePlans: LICENSE_PLANS.map(({ code, name, label, shortLabel, isPro }) => ({
        code, name, label, shortLabel, isPro
      }))
    };

    if (isAdmin) {
      const users = db.queryAll("SELECT id, username, displayName, role, isActive FROM users ORDER BY id ASC");
      const todayMovs = movements.filter((m) => m.dateKey === todayKey);
      const selectedMovs = movements.filter((m) => m.dateKey === requestedDate);
      const last7 = lastNDates(requestedDate, 7);

      const mermas = selectedMovs.filter((m) => m.type === "SHRINKAGE");
      const totalMerma = Math.max(0.01, mermas.reduce((s, m) => s + Number(m.totalAmount), 0));
      const reasonMap = new Map();
      for (const m of mermas) {
        const key = (m.reason || "").trim() || "Sin motivo";
        const cur = reasonMap.get(key) || { reason: key, cost: 0, count: 0, quantity: 0 };
        cur.cost += Number(m.totalAmount);
        cur.count += 1;
        cur.quantity += Number(m.quantity);
        reasonMap.set(key, cur);
      }

      const topMap = new Map();
      for (const m of selectedMovs.filter((x) => x.type === "SALE")) {
        const key = `${m.productName}\u0000${m.unit}`;
        const cur = topMap.get(key) || { productName: m.productName, unit: m.unit, quantity: 0, revenue: 0, profit: 0 };
        cur.quantity += Number(m.quantity);
        cur.revenue += Number(m.totalAmount);
        cur.profit += Number(m.profit);
        topMap.set(key, cur);
      }

      const invCost = productsRaw.reduce((s, p) => s + Number(p.stock) * Number(p.costPrice), 0);
      const invSale = productsRaw.reduce((s, p) => s + Number(p.stock) * Number(p.salePrice), 0);
      const lifeSalesArr = movements.filter((m) => m.type === "SALE");
      const lifeSales = lifeSalesArr.reduce((s, m) => s + Number(m.totalAmount), 0);
      const lifeCogs = lifeSalesArr.reduce((s, m) => s + Number(m.quantity) * Number(m.unitCost), 0);
      const lifeShrink = movements.filter((m) => m.type === "SHRINKAGE").reduce((s, m) => s + Number(m.totalAmount), 0);

      root.users = users.map((u) => ({
        id: Number(u.id),
        username: u.username,
        displayName: u.displayName,
        role: u.role,
        isActive: Boolean(u.isActive)
      }));
      root.todaySummary = db.buildSummary(todayKey, todayMovs);
      root.todayMovements = todayMovs.slice(0, 40).map((m) => db.serializeMovement(m));
      root.selectedDaySummary = db.buildSummary(requestedDate, selectedMovs);
      root.selectedDayMovements = selectedMovs.map((m) => db.serializeMovement(m));
      root.selectedDayShrinkageByReason = [...reasonMap.values()]
        .sort((a, b) => b.cost - a.cost)
        .map((r) => ({ ...r, share: Math.min(1, Math.max(0, r.cost / totalMerma)) }));
      root.selectedDayTopProducts = [...topMap.values()].sort((a, b) => b.revenue - a.revenue).slice(0, 5);
      root.weeklyTrend = last7.map((key) => {
        const s = db.buildSummary(key, movements.filter((m) => m.dateKey === key));
        return { dateKey: key, label: dateKeyToShortDay(key), sales: s.salesRevenue, netProfit: s.netProfit, shrinkage: s.shrinkageCost };
      });
      root.overview = {
        productCount: productsRaw.length,
        totalUnits: productsRaw.reduce((s, p) => s + Number(p.stock), 0),
        inventoryCostValue: invCost,
        inventorySaleValue: invSale,
        potentialProfit: invSale - invCost,
        lowStockCount: productsRaw.filter((p) => Number(p.stock) <= Number(p.minStock)).length,
        outOfStockCount: productsRaw.filter((p) => Number(p.stock) <= 0).length,
        lifetimeSales: lifeSales,
        lifetimeShrinkage: lifeShrink,
        lifetimeNetProfit: (lifeSales - lifeCogs) - lifeShrink,
        totalMovementCount: movements.length
      };
      root.cashClosures = closures.map((c) => db.serializeClosure(c));
      root.selectedDayClosures = closures.filter((c) => c.dateKey === requestedDate).map((c) => db.serializeClosure(c));
      root.selectedDaySessions = sessionsList
        .filter((s) => s.dateKey === requestedDate || (s.closedAt && todayDateKey(Number(s.closedAt)) === requestedDate))
        .map((s) => db.serializeSession(s));
      root.shrinkageReasons = MARKET_CATALOG.shrinkageReasons;
      root.reduceReasons = MARKET_CATALOG.reduceReasons;
      root.businessTypes = MARKET_CATALOG.businessTypes;
    }

    return root;
  }

  async function handleApi(req, res, urlObj) {
    const pathname = urlObj.pathname;
    const method = (req.method || "GET").toUpperCase();

    if (pathname === "/api/ping" && (method === "GET" || method === "HEAD")) {
      return sendJson(res, 200, { ok: true, name: "Mercadito PC", version: "10.0" });
    }

    if (pathname.startsWith("/api/photos/") && (method === "GET" || method === "HEAD")) {
      const token = extractToken(req) || parseCookies(req)[PHOTO_COOKIE_NAME];
      if (!findSession(token)) return sendError(res, 401, "No autorizado.");
      const rawName = decodeURIComponent(pathname.slice("/api/photos/".length));
      const safeName = path.basename(rawName);
      if (!/\.(jpg|jpeg|png)$/i.test(safeName)) return sendError(res, 400, "Nombre inválido.");
      const filePath = path.join(db.photosDir, safeName);
      if (!fs.existsSync(filePath)) return sendError(res, 404, "Imagen no encontrada.");
      const data = fs.readFileSync(filePath);
      const ext = path.extname(safeName).toLowerCase();
      res.writeHead(200, {
        "Content-Type": MIME[ext] || "image/jpeg",
        "Content-Length": data.length,
        "Cache-Control": "private, max-age=3600"
      });
      res.end(method === "HEAD" ? undefined : data);
      return;
    }

    if (pathname === "/api/login-users" && method === "GET") {
      const users = db.queryAll("SELECT username, displayName, role FROM users WHERE isActive = 1 ORDER BY id ASC");
      return sendJson(res, 200, {
        businessName: db.settings.businessName,
        businessType: db.settings.businessType,
        themeMode: db.settings.themeMode,
        users
      });
    }

    if (pathname === "/api/login" && method === "POST") {
      const body = await readBodyJson(req);
      const auth = db.authenticate(body.username, body.password);
      if (!auth.ok) return sendError(res, 401, auth.error);
      const token = crypto.randomBytes(24).toString("hex");
      sessions.set(token, { token, userId: auth.user.id, createdAt: Date.now() });
      const cookie = `${PHOTO_COOKIE_NAME}=${token}; Path=/api/photos; Max-Age=86400; HttpOnly; SameSite=Lax`;
      return sendJson(res, 200, { token, user: auth.user }, { "Set-Cookie": cookie });
    }

    const token = extractToken(req);
    const session = findSession(token);
    if (!session) return sendError(res, 401, "Sesión expirada o no válida. Inicia sesión de nuevo.");
    const liveUser = db.getActiveUserById(session.userId);
    if (!liveUser) {
      sessions.delete(token);
      return sendError(res, 401, "Este usuario fue desactivado o eliminado.");
    }

    if (pathname === "/api/logout" && method === "POST") {
      sessions.delete(token);
      const clear = `${PHOTO_COOKIE_NAME}=; Path=/api/photos; Max-Age=0; HttpOnly; SameSite=Lax`;
      return sendJson(res, 200, { ok: true }, { "Set-Cookie": clear });
    }

    if (pathname === "/api/state" && method === "GET") {
      const clientVersion = Number(urlObj.searchParams.get("version") || -1);
      const todayKey = todayDateKey();
      const rawDate = urlObj.searchParams.get("date") || "";
      const requestedDate = /^\d{4}-\d{2}-\d{2}$/.test(rawDate) ? rawDate : todayKey;
      const lastDate = urlObj.searchParams.get("lastDate") || "";
      if (clientVersion === db.dataVersion && (!lastDate || lastDate === requestedDate)) {
        return sendJson(res, 200, { unchanged: true, version: db.dataVersion, nowMillis: Date.now() });
      }
      return sendJson(res, 200, buildFullState(liveUser, requestedDate));
    }

    if (pathname === "/api/sales" && method === "POST") {
      const body = await readBodyJson(req);
      const activeSession = db.queryOne("SELECT * FROM cash_register_sessions WHERE isOpen = 1 ORDER BY openedAt DESC LIMIT 1");
      if (!activeSession) return sendError(res, 400, "La caja está cerrada. Abre la caja antes de cobrar.");
      const rawItems = Array.isArray(body.items) ? body.items : [];
      const items = rawItems
        .map((x) => ({ productId: Number(x.productId), quantity: Number(x.quantity) }))
        .filter((x) => x.productId > 0 && Number.isFinite(x.quantity) && x.quantity > 0);
      if (!items.length) return sendError(res, 400, "El ticket está vacío.");

      const allProducts = db.queryAll("SELECT * FROM products");
      const byId = new Map(allProducts.map((p) => [Number(p.id), p]));
      for (const it of items) {
        const p = byId.get(it.productId);
        if (!p) return sendError(res, 400, `Producto #${it.productId} no encontrado.`);
        if (Number(p.stock) + 1e-6 < it.quantity) {
          return sendError(res, 400, `Stock insuficiente para "${p.name}".`);
        }
      }

      const subtotal = items.reduce((s, it) => s + Number(byId.get(it.productId).salePrice) * it.quantity, 0);
      const reqDisc = Number(body.discountAmount || 0);
      const discount = liveUser.role === "ADMIN" && Number.isFinite(reqDisc) ? Math.min(Math.max(0, reqDisc), subtotal) : 0;
      const finalTotal = Math.max(0, subtotal - discount);
      const factor = subtotal > 0 ? (subtotal - discount) / subtotal : 1;

      const rawPm = String(body.paymentMethod || "CASH").toUpperCase();
      let cashPortion = finalTotal;
      let transferPortion = 0;
      if (rawPm === "TRANSFER") {
        cashPortion = 0;
        transferPortion = finalTotal;
      } else if (rawPm === "MIXED") {
        const tr = Number(body.transferAmount || 0);
        transferPortion = Number.isFinite(tr) ? Math.min(Math.max(0, tr), finalTotal) : 0;
        cashPortion = Math.max(0, finalTotal - transferPortion);
      }
      const effPm = transferPortion <= 0.004 ? "CASH" : (cashPortion <= 0.004 ? "TRANSFER" : "MIXED");

      const accountId = String(body.accountId || "").trim();
      const account = accountId ? db.posAccounts.find((a) => a.id === accountId) : null;
      const rawNote = String(body.note || "").trim().slice(0, 200);
      const note = account
        ? (rawNote.startsWith(`[${account.name}]`) ? rawNote : [`[${account.name}]`, rawNote].filter(Boolean).join(" "))
        : rawNote;

      const saleTs = Date.now();
      const dateKey = todayDateKey(saleTs);
      const ticketItems = [];

      db.db.run("BEGIN TRANSACTION;");
      try {
        for (const it of items) {
          const p = byId.get(it.productId);
          const effUnitPrice = Number(p.salePrice) * factor;
          const lineTotal = effUnitPrice * it.quantity;
          const lineProfit = lineTotal - (Number(p.costPrice) * it.quantity);
          const lineRatio = finalTotal > 0 ? lineTotal / finalTotal : 0;
          const lineCash = cashPortion * lineRatio;
          const lineTransfer = transferPortion * lineRatio;

          db.run("UPDATE products SET stock = MAX(0, stock - ?), updatedAt = ? WHERE id = ?", [it.quantity, saleTs, p.id]);
          db.run(
            `INSERT INTO movements (
              productId, productName, category, unit, type, quantity, unitCost, unitPrice,
              totalAmount, profit, reason, dateKey, timestamp, performedBy, paymentMethod,
              cashAmount, transferAmount
            ) VALUES (?, ?, ?, ?, 'SALE', ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)`,
            [
              p.id, p.name, p.category, p.unit, it.quantity, Number(p.costPrice), effUnitPrice,
              lineTotal, lineProfit, note, dateKey, saleTs, liveUser.displayName, effPm,
              lineCash, lineTransfer
            ]
          );
          ticketItems.push({
            name: p.name,
            unit: p.unit,
            quantity: it.quantity,
            unitPrice: effUnitPrice,
            lineTotal
          });
        }
        db.db.run("COMMIT;");
      } catch (e) {
        db.db.run("ROLLBACK;");
        return sendError(res, 500, "No se pudo registrar la venta.");
      }

      if (accountId) {
        db.posAccounts = db.posAccounts.filter((a) => a.id !== accountId);
        db.persistAccounts();
      }
      db.persistDb();
      db.bumpVersion();

      const ticket = {
        ticketNumber: `#${String(saleTs % 100000).padStart(5, "0")}`,
        timestamp: saleTs,
        cashierName: liveUser.displayName,
        subtotal,
        discountAmount: discount,
        total: finalTotal,
        paymentMethod: effPm,
        paymentMethodLabel: PAYMENT_META[effPm].label,
        cashAmount: cashPortion,
        transferAmount: transferPortion,
        note,
        items: ticketItems
      };
      return sendJson(res, 200, { message: "Venta registrada.", ticket, sessionId: Number(activeSession.id) });
    }

    if (pathname === "/api/register/open" && method === "POST") {
      const body = await readBodyJson(req);
      const existing = db.queryOne("SELECT * FROM cash_register_sessions WHERE isOpen = 1 LIMIT 1");
      if (existing) return sendError(res, 400, "La caja ya está abierta.");
      const openingCash = Math.max(0, Number(body.openingCash || 0) || 0);
      const note = String(body.note || "").trim().slice(0, 200);
      const now = Date.now();
      const id = db.run(
        `INSERT INTO cash_register_sessions
         (dateKey, openedAt, openedByUserId, openedByName, openedByRole, openingCash, openingNote, isOpen)
         VALUES (?, ?, ?, ?, ?, ?, ?, 1)`,
        [todayDateKey(now), now, liveUser.id, liveUser.displayName, liveUser.role, openingCash, note]
      );
      db.persistDb();
      db.bumpVersion();
      const saved = db.queryOne("SELECT * FROM cash_register_sessions WHERE id = ?", [id]);
      return sendJson(res, 200, { message: "Caja abierta.", session: db.serializeSession(saved) });
    }

    if (pathname === "/api/register/close" && method === "POST") {
      const body = await readBodyJson(req);
      const todayKey = todayDateKey();
      const activeSession = db.queryOne("SELECT * FROM cash_register_sessions WHERE isOpen = 1 ORDER BY openedAt DESC LIMIT 1");
      const allMovs = db.queryAll("SELECT * FROM movements");
      const closures = db.queryAll("SELECT * FROM cash_closures");
      const todayClosures = closures.filter((c) => c.dateKey === todayKey);
      const lastClosureAt = todayClosures.length ? Math.max(...todayClosures.map((c) => Number(c.closedAt))) : null;
      const startedAt = activeSession ? Number(activeSession.openedAt) : (lastClosureAt || millisFromDateKey(todayKey));
      const now = Date.now();

      const windowMovs = activeSession
        ? allMovs.filter((m) => Number(m.timestamp) >= Number(activeSession.openedAt))
        : lastClosureAt
          ? allMovs.filter((m) => m.dateKey === todayKey && Number(m.timestamp) > lastClosureAt)
          : allMovs.filter((m) => m.dateKey === todayKey);

      const sales = windowMovs.filter((m) => m.type === "SALE");
      const shrink = windowMovs.filter((m) => m.type === "SHRINKAGE");
      const totalSales = sales.reduce((s, m) => s + Number(m.totalAmount), 0);
      const totalCost = sales.reduce((s, m) => s + Number(m.quantity) * Number(m.unitCost), 0);
      const totalShrinkage = shrink.reduce((s, m) => s + Number(m.totalAmount), 0);
      const netProfit = (totalSales - totalCost) - totalShrinkage;
      const cashSales = sales.reduce((s, m) => {
        const hasSplit = Number(m.cashAmount) > 0 || Number(m.transferAmount) > 0;
        return s + (hasSplit ? Number(m.cashAmount) : Number(m.totalAmount));
      }, 0);
      const openingCash = body.openingCash != null && Number.isFinite(Number(body.openingCash))
        ? Math.max(0, Number(body.openingCash))
        : (activeSession ? Number(activeSession.openingCash) : 0);
      const expected = openingCash + cashSales;
      const counted = body.countedCash != null && body.countedCash !== "" && Number.isFinite(Number(body.countedCash))
        ? Math.max(0, Number(body.countedCash))
        : null;
      const diff = counted == null ? 0 : counted - expected;
      const note = String(body.note || "").trim().slice(0, 250);

      const bMap = new Map();
      for (const m of sales) {
        const key = `${m.productName}\u0000${m.category}\u0000${m.unit}`;
        const cur = bMap.get(key) || { productName: m.productName, category: m.category, unit: m.unit, quantity: 0, totalAmount: 0, totalCost: 0 };
        cur.quantity += Number(m.quantity);
        cur.totalAmount += Number(m.totalAmount);
        cur.totalCost += Number(m.quantity) * Number(m.unitCost);
        bMap.set(key, cur);
      }
      const breakdown = [...bMap.values()].sort((a, b) => b.totalAmount - a.totalAmount);

      const closureId = db.run(
        `INSERT INTO cash_closures (
          dateKey, startedAt, closedAt, closedByUserId, closedByName, openingCash,
          totalSales, totalCost, totalShrinkage, netProfit, saleTicketsCount, saleItemsCount,
          unitsSold, expectedCash, countedCash, difference, breakdownJson, note
        ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)`,
        [
          todayKey, startedAt, now, liveUser.id, liveUser.displayName, openingCash,
          totalSales, totalCost, totalShrinkage, netProfit,
          new Set(sales.map((m) => Number(m.timestamp))).size,
          sales.length,
          sales.reduce((s, m) => s + Number(m.quantity), 0),
          expected, counted, diff, JSON.stringify(breakdown), note
        ]
      );
      if (activeSession) {
        db.run(
          `UPDATE cash_register_sessions
           SET isOpen = 0, closedAt = ?, closedByUserId = ?, closedByName = ?, closedByRole = ?,
               closureId = ?, totalSales = ?, expectedCash = ?, countedCash = ?, difference = ?, closingNote = ?
           WHERE id = ?`,
          [now, liveUser.id, liveUser.displayName, liveUser.role, closureId, totalSales, expected, counted, diff, note, activeSession.id]
        );
      }
      db.persistDb();
      db.bumpVersion();
      const saved = db.queryOne("SELECT * FROM cash_closures WHERE id = ?", [closureId]);
      return sendJson(res, 200, { message: "Cierre de caja guardado.", closure: db.serializeClosure(saved) });
    }

    if (pathname === "/api/pos-accounts" && method === "POST") {
      const body = await readBodyJson(req);
      const kind = String(body.kind || "CLIENT").toUpperCase() === "TABLE" ? "TABLE" : "CLIENT";
      const allowed = (kind === "CLIENT" && db.settings.storeModeEnabled) || (kind === "TABLE" && db.settings.restaurantModeEnabled);
      if (!allowed) return sendError(res, 400, `El modo ${kind === "TABLE" ? "Mesa" : "Cliente"} no está habilitado.`);
      const used = new Set(db.posAccounts.filter((a) => a.kind === kind).map((a) => a.number));
      let nextNum = 1;
      while (used.has(nextNum)) nextNum++;
      const label = kind === "TABLE" ? "Mesa" : "Cliente";
      const name = String(body.name || "").trim().slice(0, 40) || `${label} ${nextNum}`;
      const now = Date.now();
      const acc = {
        id: `${kind.toLowerCase()}_${crypto.randomUUID().slice(0, 8)}`,
        kind,
        number: nextNum,
        name,
        items: {},
        discount: 0,
        note: "",
        paymentMethod: "CASH",
        splitTransferInput: "",
        splitCashInput: "",
        createdAt: now,
        updatedAt: now
      };
      db.posAccounts.push(acc);
      db.persistAccounts();
      db.bumpVersion();
      const productsById = new Map(db.queryAll("SELECT * FROM products").map((p) => [Number(p.id), p]));
      return sendJson(res, 200, {
        message: `${acc.name} abierto.`,
        accountId: acc.id,
        posAccounts: db.serializePosAccounts(productsById)
      });
    }

    if (pathname.startsWith("/api/pos-accounts/") && method === "PUT") {
      const id = pathname.slice("/api/pos-accounts/".length).trim();
      const acc = db.posAccounts.find((a) => a.id === id);
      if (!acc) return sendError(res, 404, "La cuenta ya no existe.");
      const body = await readBodyJson(req);
      if (Array.isArray(body.items)) {
        const nextItems = {};
        for (const it of body.items) {
          const pid = Number(it.productId);
          const qty = Number(it.quantity);
          if (pid > 0 && Number.isFinite(qty) && qty > 0.0001) nextItems[String(pid)] = qty;
        }
        acc.items = nextItems;
      }
      if (body.name !== undefined) {
        const n = String(body.name || "").trim().slice(0, 40);
        if (n) acc.name = n;
      }
      if (body.note !== undefined) acc.note = String(body.note || "").slice(0, 200);
      if (body.discount !== undefined && liveUser.role === "ADMIN") {
        const d = Number(body.discount);
        if (Number.isFinite(d)) acc.discount = Math.max(0, d);
      }
      if (body.paymentMethod && PAYMENT_META[String(body.paymentMethod).toUpperCase()]) {
        acc.paymentMethod = String(body.paymentMethod).toUpperCase();
      }
      if (body.splitTransferInput !== undefined) acc.splitTransferInput = String(body.splitTransferInput || "");
      if (body.splitCashInput !== undefined) acc.splitCashInput = String(body.splitCashInput || "");
      acc.updatedAt = Date.now();
      db.persistAccounts();
      db.bumpVersion();
      return sendJson(res, 200, { ok: true });
    }

    if (pathname.startsWith("/api/pos-accounts/") && method === "DELETE") {
      const id = pathname.slice("/api/pos-accounts/".length).trim();
      const target = db.posAccounts.find((a) => a.id === id);
      if (!target) return sendError(res, 404, "La cuenta ya no existe.");
      db.posAccounts = db.posAccounts.filter((a) => a.id !== id);
      db.persistAccounts();
      db.bumpVersion();
      return sendJson(res, 200, { message: `${target.name} eliminada.` });
    }

    // ---- SOLO ADMINISTRADOR ----
    if (liveUser.role !== "ADMIN") {
      return sendError(res, 403, "Acción reservada solo para el administrador.");
    }

    if (pathname === "/api/products" && method === "POST") {
      const body = await readBodyJson(req);
      const name = String(body.name || "").trim();
      if (!name) return sendError(res, 400, "El nombre del producto es obligatorio.");
      const costPrice = Number(body.costPrice);
      const salePrice = Number(body.salePrice);
      const stock = Number(body.stock || 0);
      const minStock = Number(body.minStock || 0);
      if (![costPrice, salePrice, stock, minStock].every((n) => Number.isFinite(n) && n >= 0)) {
        return sendError(res, 400, "Revisa los valores numéricos del producto.");
      }
      let imageFileName = "";
      let imageUpdatedAt = 0;
      if (body.photoBase64) {
        imageFileName = saveBase64Photo(db.photosDir, body.photoBase64);
        imageUpdatedAt = Date.now();
      }
      const now = Date.now();
      db.run(
        `INSERT INTO products (name, category, unit, costPrice, salePrice, stock, minStock, notes, createdAt, updatedAt, imageFileName, imageUpdatedAt, syncKey)
         VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)`,
        [
          name,
          String(body.category || "Otros").trim() || "Otros",
          String(body.unit || "pza").trim() || "pza",
          costPrice, salePrice, stock, minStock,
          String(body.notes || "").trim(),
          now, now, imageFileName, imageUpdatedAt, crypto.randomUUID()
        ]
      );
      db.persistDb();
      db.bumpVersion();
      return sendJson(res, 200, { message: `Producto "${name}" agregado.` });
    }

    if (pathname.startsWith("/api/products/") && method === "PUT") {
      const id = Number(pathname.slice("/api/products/".length));
      const existing = db.queryOne("SELECT * FROM products WHERE id = ?", [id]);
      if (!existing) return sendError(res, 404, "Producto no encontrado.");
      const body = await readBodyJson(req);
      let imageFileName = existing.imageFileName || "";
      let imageUpdatedAt = Number(existing.imageUpdatedAt || 0);
      if (body.removePhoto) {
        removePhotoFile(db.photosDir, imageFileName);
        imageFileName = "";
        imageUpdatedAt = Date.now();
      } else if (body.photoBase64) {
        const nextFile = saveBase64Photo(db.photosDir, body.photoBase64);
        removePhotoFile(db.photosDir, imageFileName);
        imageFileName = nextFile;
        imageUpdatedAt = Date.now();
      }
      const costPrice = body.costPrice != null ? Number(body.costPrice) : Number(existing.costPrice);
      const salePrice = body.salePrice != null ? Number(body.salePrice) : Number(existing.salePrice);
      const minStock = body.minStock != null ? Number(body.minStock) : Number(existing.minStock);
      if (![costPrice, salePrice, minStock].every((n) => Number.isFinite(n) && n >= 0)) {
        return sendError(res, 400, "Valores numéricos inválidos.");
      }
      const name = String(body.name ?? existing.name).trim() || existing.name;
      db.run(
        `UPDATE products SET name = ?, category = ?, unit = ?, costPrice = ?, salePrice = ?, minStock = ?, notes = ?,
         imageFileName = ?, imageUpdatedAt = ?, updatedAt = ? WHERE id = ?`,
        [
          name,
          String(body.category ?? existing.category).trim() || existing.category,
          String(body.unit ?? existing.unit).trim() || existing.unit,
          costPrice, salePrice, minStock,
          String(body.notes ?? existing.notes).trim(),
          imageFileName, imageUpdatedAt, Date.now(), id
        ]
      );
      db.persistDb();
      db.bumpVersion();
      return sendJson(res, 200, { message: `Producto "${name}" actualizado.` });
    }

    if (pathname.startsWith("/api/products/") && method === "DELETE") {
      const id = Number(pathname.slice("/api/products/".length));
      const existing = db.queryOne("SELECT * FROM products WHERE id = ?", [id]);
      if (!existing) return sendError(res, 404, "Producto no encontrado.");
      removePhotoFile(db.photosDir, existing.imageFileName);
      db.run("DELETE FROM products WHERE id = ?", [id]);
      let touchedAccounts = false;
      for (const acc of db.posAccounts) {
        if (acc.items && Object.prototype.hasOwnProperty.call(acc.items, String(id))) {
          delete acc.items[String(id)];
          touchedAccounts = true;
        }
      }
      if (touchedAccounts) db.persistAccounts();
      db.persistDb();
      db.bumpVersion();
      return sendJson(res, 200, { message: `Producto "${existing.name}" eliminado.` });
    }

    if (pathname === "/api/movements" && method === "POST") {
      const body = await readBodyJson(req);
      const productId = Number(body.productId);
      const type = String(body.type || "").toUpperCase();
      const qty = Number(body.quantity);
      if (!["SALE", "RESTOCK", "ADJUSTMENT_OUT", "SHRINKAGE", "ADJUSTMENT_IN"].includes(type)) {
        return sendError(res, 400, "Tipo de movimiento inválido.");
      }
      if (!Number.isFinite(qty) || qty <= 0) return sendError(res, 400, "La cantidad debe ser mayor a cero.");
      const p = db.queryOne("SELECT * FROM products WHERE id = ?", [productId]);
      if (!p) return sendError(res, 404, "Producto no encontrado.");

      const outgoing = ["SALE", "ADJUSTMENT_OUT", "SHRINKAGE"].includes(type);
      if (outgoing && Number(p.stock) + 1e-6 < qty) return sendError(res, 400, "Stock insuficiente.");

      const customPrice = body.customUnitPrice != null && body.customUnitPrice !== "" && Number.isFinite(Number(body.customUnitPrice))
        ? Math.max(0, Number(body.customUnitPrice))
        : null;
      const unitCost = Number(p.costPrice);
      const unitPrice = type === "SALE"
        ? (customPrice ?? Number(p.salePrice))
        : (type === "RESTOCK" ? (customPrice ?? unitCost) : unitCost);
      const totalAmount = unitPrice * qty;
      const profit = type === "SALE" ? (unitPrice - unitCost) * qty : (type === "SHRINKAGE" ? -totalAmount : 0);
      const dateKey = /^\d{4}-\d{2}-\d{2}$/.test(body.dateKey || "") ? body.dateKey : todayDateKey();
      const now = Date.now();
      const nextStock = outgoing ? Math.max(0, Number(p.stock) - qty) : Number(p.stock) + qty;
      const nextCost = type === "RESTOCK" && customPrice != null ? customPrice : unitCost;

      db.run("UPDATE products SET stock = ?, costPrice = ?, updatedAt = ? WHERE id = ?", [nextStock, nextCost, now, p.id]);
      db.run(
        `INSERT INTO movements (productId, productName, category, unit, type, quantity, unitCost, unitPrice,
         totalAmount, profit, reason, dateKey, timestamp, performedBy, paymentMethod, cashAmount, transferAmount)
         VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 'CASH', ?, 0)`,
        [p.id, p.name, p.category, p.unit, type, qty, unitCost, unitPrice, totalAmount, profit,
          String(body.reason || "").trim(), dateKey, now, liveUser.displayName, type === "SALE" ? totalAmount : 0]
      );
      db.persistDb();
      db.bumpVersion();
      return sendJson(res, 200, { message: "Movimiento registrado." });
    }

    if (pathname.startsWith("/api/movements/") && method === "DELETE") {
      const id = Number(pathname.slice("/api/movements/".length));
      const m = db.queryOne("SELECT * FROM movements WHERE id = ?", [id]);
      if (!m) return sendError(res, 404, "Movimiento no encontrado.");
      if (m.productId != null) {
        const outgoing = ["SALE", "ADJUSTMENT_OUT", "SHRINKAGE"].includes(m.type);
        const delta = outgoing ? Number(m.quantity) : -Number(m.quantity);
        db.run("UPDATE products SET stock = MAX(0, stock + ?), updatedAt = ? WHERE id = ?", [delta, Date.now(), m.productId]);
      }
      db.run("DELETE FROM movements WHERE id = ?", [id]);
      db.persistDb();
      db.bumpVersion();
      return sendJson(res, 200, { message: "Movimiento deshecho." });
    }

    if (pathname === "/api/categories" && method === "POST") {
      const name = String((await readBodyJson(req)).name || "").trim();
      if (!name) return sendError(res, 400, "Nombre inválido.");
      try {
        db.run("INSERT INTO categories (name) VALUES (?)", [name]);
      } catch (err) {
        if (isUniqueConstraintError(err)) return sendError(res, 400, "Ya existe una categoría con ese nombre.");
        throw err;
      }
      db.persistDb(); db.bumpVersion();
      return sendJson(res, 200, { message: `Categoría "${name}" agregada.` });
    }
    if (pathname.startsWith("/api/categories/") && method === "PUT") {
      const id = Number(pathname.slice("/api/categories/".length));
      const cat = db.queryOne("SELECT * FROM categories WHERE id = ?", [id]);
      if (!cat) return sendError(res, 404, "Categoría no encontrada.");
      const name = String((await readBodyJson(req)).name || "").trim();
      if (!name) return sendError(res, 400, "Nombre inválido.");
      try {
        db.run("UPDATE categories SET name = ? WHERE id = ?", [name, id]);
        db.run("UPDATE products SET category = ? WHERE category = ?", [name, cat.name]);
      } catch (err) {
        if (isUniqueConstraintError(err)) return sendError(res, 400, "Ya existe una categoría con ese nombre.");
        throw err;
      }
      db.persistDb(); db.bumpVersion();
      return sendJson(res, 200, { message: "Categoría actualizada." });
    }
    if (pathname.startsWith("/api/categories/") && method === "DELETE") {
      const id = Number(pathname.slice("/api/categories/".length));
      const cat = db.queryOne("SELECT * FROM categories WHERE id = ?", [id]);
      if (!cat) return sendError(res, 404, "Categoría no encontrada.");
      db.run("DELETE FROM categories WHERE id = ?", [id]);
      db.persistDb(); db.bumpVersion();
      return sendJson(res, 200, { message: "Categoría eliminada." });
    }

    if (pathname === "/api/units" && method === "POST") {
      const name = String((await readBodyJson(req)).name || "").trim();
      if (!name) return sendError(res, 400, "Nombre inválido.");
      try {
        db.run("INSERT INTO units (name) VALUES (?)", [name]);
      } catch (err) {
        if (isUniqueConstraintError(err)) return sendError(res, 400, "Ya existe una unidad con ese nombre.");
        throw err;
      }
      db.persistDb(); db.bumpVersion();
      return sendJson(res, 200, { message: `Unidad "${name}" agregada.` });
    }
    if (pathname.startsWith("/api/units/") && method === "PUT") {
      const id = Number(pathname.slice("/api/units/".length));
      const u = db.queryOne("SELECT * FROM units WHERE id = ?", [id]);
      if (!u) return sendError(res, 404, "Unidad no encontrada.");
      const name = String((await readBodyJson(req)).name || "").trim();
      if (!name) return sendError(res, 400, "Nombre inválido.");
      try {
        db.run("UPDATE units SET name = ? WHERE id = ?", [name, id]);
        db.run("UPDATE products SET unit = ? WHERE unit = ?", [name, u.name]);
      } catch (err) {
        if (isUniqueConstraintError(err)) return sendError(res, 400, "Ya existe una unidad con ese nombre.");
        throw err;
      }
      db.persistDb(); db.bumpVersion();
      return sendJson(res, 200, { message: "Unidad actualizada." });
    }
    if (pathname.startsWith("/api/units/") && method === "DELETE") {
      const id = Number(pathname.slice("/api/units/".length));
      const u = db.queryOne("SELECT * FROM units WHERE id = ?", [id]);
      if (!u) return sendError(res, 404, "Unidad no encontrada.");
      db.run("DELETE FROM units WHERE id = ?", [id]);
      db.persistDb(); db.bumpVersion();
      return sendJson(res, 200, { message: "Unidad eliminada." });
    }

    if (pathname === "/api/users" && method === "POST") {
      const body = await readBodyJson(req);
      const username = String(body.username || "").trim().toLowerCase();
      const displayName = String(body.displayName || "").trim();
      const password = String(body.password || "");
      if (!username || !displayName || password.length < 4) {
        return sendError(res, 400, "Usuario, nombre y contraseña (mín. 4 caracteres) son obligatorios.");
      }
      const now = Date.now();
      try {
        db.run(
          "INSERT INTO users (username, displayName, role, passwordHash, isActive, createdAt, updatedAt) VALUES (?, ?, 'CASHIER', ?, 1, ?, ?)",
          [username, displayName, hashPassword(password), now, now]
        );
      } catch (err) {
        if (isUniqueConstraintError(err)) return sendError(res, 400, "Ese nombre de usuario ya existe.");
        throw err;
      }
      db.persistDb(); db.bumpVersion();
      return sendJson(res, 200, { message: `Dependiente "${displayName}" creado.` });
    }
    if (pathname.startsWith("/api/users/") && method === "PUT") {
      const id = Number(pathname.slice("/api/users/".length));
      const u = db.queryOne("SELECT * FROM users WHERE id = ?", [id]);
      if (!u) return sendError(res, 404, "Usuario no encontrado.");
      const body = await readBodyJson(req);
      const displayName = String(body.displayName ?? u.displayName).trim() || u.displayName;
      const isActive = body.isActive !== undefined ? (body.isActive ? 1 : 0) : u.isActive;
      const newHash = body.newPassword ? hashPassword(body.newPassword) : u.passwordHash;
      db.run("UPDATE users SET displayName = ?, passwordHash = ?, isActive = ?, updatedAt = ? WHERE id = ?",
        [displayName, newHash, isActive, Date.now(), id]);
      db.persistDb(); db.bumpVersion();
      return sendJson(res, 200, { message: "Perfil actualizado." });
    }
    if (pathname.startsWith("/api/users/") && method === "DELETE") {
      const id = Number(pathname.slice("/api/users/".length));
      if (id === liveUser.id) return sendError(res, 400, "No puedes eliminar tu propio perfil activo.");
      const u = db.queryOne("SELECT * FROM users WHERE id = ?", [id]);
      if (!u) return sendError(res, 404, "Usuario no encontrado.");
      db.run("DELETE FROM users WHERE id = ?", [id]);
      db.persistDb(); db.bumpVersion();
      return sendJson(res, 200, { message: "Usuario eliminado." });
    }

    if (pathname === "/api/business" && method === "PUT") {
      const body = await readBodyJson(req);
      db.settings.businessName = String(body.businessName ?? db.settings.businessName).trim() || "Mi Mercado";
      db.settings.businessType = String(body.businessType ?? db.settings.businessType).trim() || "Mercado / Agro";
      db.settings.ownerName = String(body.ownerName ?? db.settings.ownerName).trim();
      db.settings.phone = String(body.phone ?? db.settings.phone).trim();
      db.settings.address = String(body.address ?? db.settings.address).trim();
      db.settings.businessUpdatedAt = Date.now();
      db.persistSettings(); db.bumpVersion();
      return sendJson(res, 200, { message: "Datos del negocio actualizados." });
    }

    if (pathname === "/api/settings/appearance" && method === "PUT") {
      const body = await readBodyJson(req);
      if (body.themeMode && ["SYSTEM", "LIGHT", "DARK"].includes(String(body.themeMode).toUpperCase())) {
        db.settings.themeMode = String(body.themeMode).toUpperCase();
      }
      if (body.currencySymbol) {
        const cur = String(body.currencySymbol).trim().toUpperCase();
        if (MARKET_CATALOG.currencies.includes(cur)) db.settings.currencySymbol = cur;
      }
      db.persistSettings(); db.bumpVersion();
      return sendJson(res, 200, { message: "Apariencia actualizada." });
    }

    if (pathname === "/api/license/renew" && method === "POST") {
      const body = await readBodyJson(req);
      if (!db.verifyMasterPassword(body.masterPassword)) {
        return sendError(res, 403, "Contraseña maestra incorrecta. Solo el dueño puede renovar la licencia.");
      }
      const now = Date.now();
      if (body.customDays != null) {
        const days = Number(body.customDays);
        if (!Number.isInteger(days) || days < 1 || days > 36500) {
          return sendError(res, 400, "Introduce una cantidad válida de días entre 1 y 36500.");
        }
        const curExp = db.settings.licenseExpiresAt && db.settings.licenseExpiresAt > now ? db.settings.licenseExpiresAt : now;
        db.settings.licensePlanName = "DAYS_15";
        db.settings.licenseActivatedAt = now;
        db.settings.licenseExpiresAt = curExp + days * 86400e3;
        db.settings.licenseLastSeenAt = now;
        db.settings.licenseCustomLabel = `Personalizada (+${days} días)`;
        db.persistSettings(); db.bumpVersion();
        return sendJson(res, 200, { message: `Licencia actualizada (+${days} día(s)).` });
      }
      const plan = findLicensePlan(body.plan);
      db.settings.licensePlanName = plan.name;
      db.settings.licenseActivatedAt = now;
      db.settings.licenseExpiresAt = plan.durationMillis ? now + plan.durationMillis : null;
      db.settings.licenseLastSeenAt = now;
      db.settings.licenseCustomLabel = "";
      db.persistSettings(); db.bumpVersion();
      return sendJson(res, 200, { message: `Licencia renovada: ${plan.label}.` });
    }

    if (pathname === "/api/developer/verify" && method === "POST") {
      const body = await readBodyJson(req);
      if (!db.verifyMasterPassword(body.masterPassword)) {
        return sendError(res, 403, "Contraseña maestra incorrecta. Solo el dueño puede acceder a Desarrollador.");
      }
      return sendJson(res, 200, {
        ok: true,
        storeModeEnabled: Boolean(db.settings.storeModeEnabled),
        restaurantModeEnabled: Boolean(db.settings.restaurantModeEnabled)
      });
    }

    if (pathname === "/api/developer/modes" && method === "PUT") {
      const body = await readBodyJson(req);
      if (!db.verifyMasterPassword(body.masterPassword)) {
        return sendError(res, 403, "Contraseña maestra incorrecta. Solo el dueño puede modificar estos ajustes.");
      }
      const store = Boolean(body.storeModeEnabled);
      const rest = Boolean(body.restaurantModeEnabled);
      db.settings.storeModeEnabled = store;
      db.settings.restaurantModeEnabled = rest;
      db.persistSettings(); db.bumpVersion();
      const label = store && rest ? "Modo Tienda + Modo Restaurante" : store ? "Modo Tienda" : rest ? "Modo Restaurante" : "Modo Estándar";
      return sendJson(res, 200, { message: `Configuración de Desarrollador guardada: ${label}.` });
    }

    if (pathname === "/api/backup" && method === "GET") {
      const jsonStr = db.exportBackupJson();
      const stamp = new Date().toISOString().slice(0, 10);
      const buf = Buffer.from(jsonStr, "utf8");
      res.writeHead(200, {
        "Content-Type": "application/json; charset=utf-8",
        "Content-Length": buf.length,
        "Content-Disposition": `attachment; filename="mercadito_backup_${stamp}.json"`
      });
      return res.end(buf);
    }

    if (pathname === "/api/maintenance/clear-movements" && method === "POST") {
      db.run("DELETE FROM movements");
      db.run("DELETE FROM cash_closures");
      db.run("DELETE FROM cash_register_sessions");
      db.persistDb(); db.bumpVersion();
      return sendJson(res, 200, { message: "Historial de movimientos eliminado." });
    }

    if (pathname === "/api/maintenance/reset-all" && method === "POST") {
      db.run("DELETE FROM movements");
      db.run("DELETE FROM cash_closures");
      db.run("DELETE FROM cash_register_sessions");
      db.run("DELETE FROM products");
      db.posAccounts = [];
      db.persistAll(); db.bumpVersion();
      return sendJson(res, 200, { message: "Datos reiniciados." });
    }

    return sendError(res, 404, "Endpoint no encontrado.");
  }

  function serveStatic(req, res, pathname) {
    let rel = pathname === "/" ? "/index.html" : pathname;
    const target = path.resolve(resolvedWebDir, `.${decodeURIComponent(rel)}`);
    if (!target.startsWith(resolvedWebDir + path.sep) && target !== path.join(resolvedWebDir, "index.html")) {
      return sendError(res, 403, "Acceso denegado.");
    }
    const filePath = fs.existsSync(target) && fs.statSync(target).isFile()
      ? target
      : path.join(resolvedWebDir, "index.html");
    const ext = path.extname(filePath).toLowerCase();
    const data = fs.readFileSync(filePath);
    res.writeHead(200, {
      "Content-Type": MIME[ext] || "application/octet-stream",
      "Content-Length": data.length,
      "Cache-Control": "no-cache"
    });
    res.end((req.method || "GET").toUpperCase() === "HEAD" ? undefined : data);
  }

  const server = http.createServer(async (req, res) => {
    try {
      const urlObj = new URL(req.url || "/", `http://${req.headers.host || "127.0.0.1"}`);
      if (urlObj.pathname.startsWith("/api/")) {
        await handleApi(req, res, urlObj);
      } else {
        serveStatic(req, res, urlObj.pathname);
      }
    } catch (err) {
      sendError(res, 400, err.message || "Error procesando la solicitud.");
    }
  });

  return new Promise((resolve, reject) => {
    server.once("error", reject);
    server.listen(port, "0.0.0.0", () => {
      resolve({ port: server.address().port, close: () => server.close() });
    });
  });
}

module.exports = { startLocalServer };
