(() => {
  if (window.top !== window) return;

  let port;
  try {
    port = browser.runtime.connectNative("oopsInsets");
  } catch (e) {
    return;
  }

  let currentTop = 0;
  let currentBottom = 0;

  function applyInsets(top, bottom) {
    currentTop = Math.max(0, Math.round(Number(top) || 0));
    currentBottom = Math.max(0, Math.round(Number(bottom) || 0));
    const root = document.documentElement;
    if (!root) return;

    root.style.paddingTop = currentTop > 0 ? currentTop + "px" : "";
    root.style.paddingBottom = currentBottom > 0 ? currentBottom + "px" : "";
    root.style.scrollPaddingTop = currentTop > 0 ? currentTop + "px" : "";
    root.style.scrollPaddingBottom = currentBottom > 0 ? currentBottom + "px" : "";
  }

  if (!document.documentElement) {
    document.addEventListener(
      "DOMContentLoaded",
      () => applyInsets(currentTop, currentBottom),
      { once: true }
    );
  }

  port.onMessage.addListener((m) => {
    if (!m || m.type !== "insets") return;
    applyInsets(m.top, m.bottom);
  });
})();
