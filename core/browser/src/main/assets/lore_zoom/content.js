(() => {
  if (window.top !== window) return;
  let port;
  try {
    port = browser.runtime.connectNative("loreZoom");
  } catch (e) {
    return;
  }

  let currentStatusBarInsetPx = 0;

  function applyStatusBarInset() {
    const root = document.documentElement;
    if (!root) return;
    if (currentStatusBarInsetPx > 0) {
      const dpr = window.devicePixelRatio || 1;
      const cssPx = Math.max(0, Math.round((currentStatusBarInsetPx / dpr) * 100) / 100);
      root.style.paddingTop = `${cssPx}px`;
      root.style.scrollPaddingTop = `${cssPx}px`;
    } else {
      root.style.paddingTop = "";
      root.style.scrollPaddingTop = "";
    }
  }

  port.onMessage.addListener((m) => {
    if (!m) return;
    if (m.type === "zoom") {
      document.documentElement.style.zoom =
        (m.value && m.value !== 1) ? String(m.value) : "";
    } else if (m.type === "statusBarInset") {
      currentStatusBarInsetPx = typeof m.valuePx === "number" ? m.valuePx : 0;
      applyStatusBarInset();
    }
  });
})();
