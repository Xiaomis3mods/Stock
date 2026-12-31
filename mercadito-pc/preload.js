"use strict";

const { contextBridge } = require("electron");

contextBridge.exposeInMainWorld("mercaditoDesktop", {
  isDesktop: true,
  platform: process.platform
});
