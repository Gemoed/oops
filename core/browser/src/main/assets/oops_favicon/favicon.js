(() => {
  if (window.top !== window) return;
  let port;
  try {
    port = browser.runtime.connectNative("oopsFavicon");
  } catch (e) {
    return;
  }

  let lastSentUrl = "";

  function scoreLink(link) {
    const rel = (link.getAttribute("rel") || "").toLowerCase();
    const tokens = rel.split(/\s+/);
    let baseScore = 0;
    if (tokens.includes("icon")) {
      baseScore = 300;
    } else if (tokens.includes("shortcut")) {
      baseScore = 200;
    } else if (
      tokens.includes("apple-touch-icon") ||
      tokens.includes("apple-touch-icon-precomposed")
    ) {
      baseScore = 100;
    } else {
      return -1;
    }

    const type = (link.getAttribute("type") || "").toLowerCase();
    const href = (link.getAttribute("href") || "").toLowerCase();
    const sizes = (link.getAttribute("sizes") || "").toLowerCase();
    let sizeBonus = 0;
    if (sizes === "any" || type === "image/svg+xml" || href.endsWith(".svg")) {
      sizeBonus = 192;
    } else {
      const match = sizes.match(/(\d+)x(\d+)/);
      if (match) {
        const dim = parseInt(match[1], 10);
        if (!Number.isNaN(dim)) {
          sizeBonus = Math.min(dim, 192);
        }
      }
    }
    return baseScore + sizeBonus;
  }

  function extractBestFavicon() {
    const head = document.head;
    if (!head) return null;
    const links = head.querySelectorAll('link[rel*="icon" i]');
    let bestUrl = null;
    let bestScore = -1;
    for (const link of links) {
      const href = link.getAttribute("href");
      if (!href || !href.trim()) continue;
      const score = scoreLink(link);
      if (score < 0) continue;
      try {
        const resolved = new URL(href.trim(), document.baseURI).href;
        if (
          resolved.startsWith("https://") ||
          resolved.startsWith("http://") ||
          resolved.startsWith("data:image/")
        ) {
          if (score > bestScore) {
            bestScore = score;
            bestUrl = resolved;
          }
        }
      } catch (e) {
        // Ignore malformed icon href
      }
    }
    return bestUrl;
  }

  function publishFavicon() {
    const url = extractBestFavicon();
    if (!url || url === lastSentUrl) return;
    lastSentUrl = url;
    try {
      port.postMessage({
        type: "oops_favicon",
        url,
        pageOrigin: window.location.origin || "",
      });
    } catch (e) {
      // Port disconnected
    }
  }

  publishFavicon();

  if (document.head && typeof MutationObserver !== "undefined") {
    const observer = new MutationObserver(() => {
      publishFavicon();
    });
    observer.observe(document.head, {
      childList: true,
      subtree: true,
      attributes: true,
      attributeFilter: ["href", "rel", "sizes"],
    });
    window.addEventListener("pagehide", () => observer.disconnect(), { once: true });
  }
})();
