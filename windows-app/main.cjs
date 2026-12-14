const { app, BrowserWindow, Menu, dialog, shell } = require("electron");
const path = require("node:path");

const APP_URL = process.env.CORTEX_WEB_URL || "https://cortex-chatbot.onrender.com/";
const APP_HOST = new URL(APP_URL).hostname;
let mainWindow;
let showingConnectionDialog = false;

function isCortexOrAuthUrl(value) {
  try {
    const url = new URL(value);
    if (url.protocol !== "https:" && url.protocol !== "http:") return false;

    const host = url.hostname.toLowerCase();
    return host === APP_HOST.toLowerCase()
      || host === "localhost"
      || host === "127.0.0.1"
      || host.endsWith(".supabase.co")
      || host === "accounts.google.com"
      || host === "google.com"
      || host.endsWith(".google.com");
  } catch {
    return false;
  }
}

function openExternal(value) {
  try {
    const url = new URL(value);
    if (url.protocol === "https:" || url.protocol === "http:") {
      shell.openExternal(url.toString()).catch(() => {});
    }
  } catch {
    // Ignore non-web links and malformed URLs.
  }
}

function showConnectionMessage(errorDescription) {
  if (showingConnectionDialog || !mainWindow || mainWindow.isDestroyed()) return;
  showingConnectionDialog = true;

  dialog.showMessageBox(mainWindow, {
    type: "warning",
    title: "Cortex could not connect",
    message: "Cortex needs an internet connection to reach the chat service.",
    detail: errorDescription || "Check your connection, then try again.",
    buttons: ["Try again", "Open Cortex in browser", "Close app"],
    defaultId: 0,
    cancelId: 2,
    noLink: true,
  }).then(({ response }) => {
    showingConnectionDialog = false;
    if (!mainWindow || mainWindow.isDestroyed()) return;

    if (response === 0) mainWindow.loadURL(APP_URL);
    if (response === 1) openExternal(APP_URL);
    if (response === 2) app.quit();
  }).catch(() => {
    showingConnectionDialog = false;
  });
}

function createWindow() {
  mainWindow = new BrowserWindow({
    title: "Cortex",
    width: 1320,
    height: 860,
    minWidth: 780,
    minHeight: 600,
    backgroundColor: "#101018",
    show: false,
    autoHideMenuBar: true,
    icon: path.join(__dirname, "assets", process.platform === "win32" ? "cortex.ico" : "cortex.png"),
    webPreferences: {
      contextIsolation: true,
      nodeIntegration: false,
      sandbox: true,
      webSecurity: true,
    },
  });

  mainWindow.once("ready-to-show", () => mainWindow.show());
  mainWindow.webContents.on("did-fail-load", (_event, code, description, url, isMainFrame) => {
    if (isMainFrame && code !== -3 && url.startsWith("http")) {
      showConnectionMessage(description);
    }
  });

  mainWindow.on("closed", () => {
    mainWindow = null;
  });

  mainWindow.loadURL(APP_URL);
}

app.whenReady().then(() => {
  app.setAppUserModelId("com.vijays.cortex.desktop");

  app.on("web-contents-created", (_event, contents) => {
    contents.on("will-navigate", (event, url) => {
      if (isCortexOrAuthUrl(url)) return;
      event.preventDefault();
      openExternal(url);
    });

    contents.setWindowOpenHandler(({ url }) => {
      if (isCortexOrAuthUrl(url)) return { action: "allow" };
      openExternal(url);
      return { action: "deny" };
    });
  });

  const template = [
    {
      label: "Cortex",
      submenu: [
        { label: "Reload", accelerator: "CmdOrCtrl+R", click: () => mainWindow?.reload() },
        { label: "Open Cortex in browser", click: () => openExternal(APP_URL) },
        { type: "separator" },
        { role: "quit" },
      ],
    },
    {
      label: "View",
      submenu: [
        { role: "resetZoom" },
        { role: "zoomIn" },
        { role: "zoomOut" },
        { type: "separator" },
        { role: "togglefullscreen" },
      ],
    },
  ];
  Menu.setApplicationMenu(Menu.buildFromTemplate(template));

  createWindow();
  app.on("activate", () => {
    if (BrowserWindow.getAllWindows().length === 0) createWindow();
  });
});

app.on("window-all-closed", () => {
  if (process.platform !== "darwin") app.quit();
});
