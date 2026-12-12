(() => {
  if (window.top !== window) return;
  let port;
  try {
    port = browser.runtime.connectNative("oopsZoom");
  } catch (e) {
    return;
  }

  port.onMessage.addListener((m) => {
    if (!m) return;
    if (m.type === "zoom") {
      document.documentElement.style.zoom =
        (m.value && m.value !== 1) ? String(m.value) : "";
    }
  });
})();
