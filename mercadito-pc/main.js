"use strict";

const { app, BrowserWindow, Menu, shell } = require("electron");
const path = require("path");
const { MercaditoDb } = require("./db");
const { startLocalServer } = require("./server");

let mainWindow = null;
let serverHandle = null;
let dbInstance = null;

async function createWindow(port) {
  Menu.setApplicationMenu(null);
  mainWindow = new BrowserWindow({
    width: 1280,
    height: 800,
    minWidth: 420,
    minHeight: 600,
    title: "Mercadito",
    icon: path.join(__dirname, "web", "icon-512.png"),
    autoHideMenuBar: true,
    webPreferences: {
      preload: path.join(__dirname, "preload.js"),
      contextIsolation: true,
      nodeIntegration: false,
      sandbox: true
    }
  });

  mainWindow.webContents.setWindowOpenHandler(({ url }) => {
    if (/^https?:\/\//i.test(url)) {
      shell.openExternal(url);
    }
    return { action: "deny" };
  });

  await mainWindow.loadURL(`http://127.0.0.1:${port}/`);
  mainWindow.on("closed", () => {
    mainWindow = null;
  });
}

async function startServerWithFallback(db, webDir, preferredPort) {
  try {
    return await startLocalServer({ db, webDir, port: preferredPort });
  } catch (err) {
    if (err && err.code === "EADDRINUSE" && preferredPort !== 0) {
      return await startLocalServer({ db, webDir, port: 0 });
    }
    throw err;
  }
}

const gotLock = app.requestSingleInstanceLock();
if (!gotLock) {
  app.quit();
} else {
  app.on("second-instance", () => {
    if (mainWindow) {
      if (mainWindow.isMinimized()) mainWindow.restore();
      mainWindow.focus();
    }
  });

  app.whenReady().then(async () => {
    const userDataDir = app.getPath("userData");
    const webDir = path.join(__dirname, "web");
    const appDir = __dirname;

    dbInstance = await MercaditoDb.create({ userDataDir, appDir });
    const preferredPort = Number(process.env.MERCADITO_PORT || 8080);
    serverHandle = await startServerWithFallback(dbInstance, webDir, preferredPort);
    await createWindow(serverHandle.port);
  }).catch((err) => {
    console.error("Error al iniciar Mercadito PC:", err);
    app.quit();
  });

  app.on("window-all-closed", () => {
    if (process.platform !== "darwin") app.quit();
  });

  app.on("before-quit", () => {
    try {
      if (dbInstance) dbInstance.persistAll();
      if (serverHandle) serverHandle.close();
    } catch (_) {}
  });
}
