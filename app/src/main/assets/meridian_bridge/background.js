let blockedHosts = new Set();
let allowedHosts = new Set();
let nativePort = null;

function hostMatchesSet(hostname, hostSet) {
  if (!hostname) return false;
  const lower = hostname.toLowerCase();
  if (hostSet.has(lower)) return true;
  const parts = lower.split(".");
  for (let i = 1; i < parts.length - 1; i++) {
    const parent = parts.slice(i).join(".");
    if (hostSet.has(parent)) return true;
  }
  return false;
}

browser.webRequest.onBeforeRequest.addListener(
  (details) => {
    try {
      if (details.type === "main_frame") return {};
      const urlObj = new URL(details.url);
      const host = urlObj.hostname;
      if (hostMatchesSet(host, allowedHosts)) return {};
      if (hostMatchesSet(host, blockedHosts)) {
        if (nativePort) {
          nativePort.postMessage({
            type: "custom_blocked",
            host: host,
            url: details.url,
            resourceType: details.type || "subresource"
          });
        }
        return { cancel: true };
      }
    } catch (e) {
      // Ignore malformed URLs
    }
    return {};
  },
  { urls: ["http://*/*", "https://*/*"] },
  ["blocking"]
);

function connectPort() {
  nativePort = browser.runtime.connectNative("meridian_bridge");
  nativePort.onMessage.addListener(async (msg) => {
    if (!msg || !msg.type) return;
    if (msg.type === "update_rules") {
      blockedHosts = new Set(Array.isArray(msg.blocked) ? msg.blocked : []);
      allowedHosts = new Set(Array.isArray(msg.allowed) ? msg.allowed : []);
      return;
    }

    if (msg.type === "extract_reader" || msg.type === "autofill") {
      try {
        const tabs = await browser.tabs.query({});
        let targetTab = tabs.find((t) => msg.targetUrl && t.url === msg.targetUrl)
          || tabs.find((t) => t.active)
          || tabs[0];
        if (!targetTab || targetTab.id == null) {
          nativePort.postMessage({
            type: msg.type + "_result",
            requestId: msg.requestId || "",
            ok: false
          });
          return;
        }
        const result = await browser.tabs.sendMessage(targetTab.id, msg);
        nativePort.postMessage({
          type: msg.type + "_result",
          requestId: msg.requestId || "",
          ok: true,
          payload: result || {}
        });
      } catch (err) {
        nativePort.postMessage({
          type: msg.type + "_result",
          requestId: msg.requestId || "",
          ok: false
        });
      }
    }
  });
}

connectPort();
