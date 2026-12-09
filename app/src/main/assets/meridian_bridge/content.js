browser.runtime.onMessage.addListener((msg) => {
  if (!msg || !msg.type) return undefined;

  if (msg.type === "extract_reader") {
    try {
      const root =
        document.querySelector("article") ||
        document.querySelector("main") ||
        document.body;
      const blocks = Array.from(
        root ? root.querySelectorAll("h1, h2, h3, p, li, blockquote") : []
      )
        .map((el) => (el.innerText || "").trim())
        .filter((t) => t.length > 28)
        .slice(0, 90);
      return Promise.resolve({
        title: document.title || "",
        paragraphs: blocks
      });
    } catch (e) {
      return Promise.resolve({ title: "", paragraphs: [] });
    }
  }

  if (msg.type === "autofill") {
    try {
      const u = typeof msg.username === "string" ? msg.username : "";
      const p = typeof msg.password === "string" ? msg.password : "";
      let filled = false;
      const inputs = Array.from(document.querySelectorAll("input"));
      const passInputs = inputs.filter(
        (el) =>
          el.type &&
          el.type.toLowerCase() === "password" &&
          !el.disabled &&
          !el.readOnly
      );
      const userInputs = inputs.filter((el) => {
        const t = (el.type || "text").toLowerCase();
        return (
          (t === "email" || t === "text" || t === "tel") &&
          !el.disabled &&
          !el.readOnly
        );
      });

      function setNativeValue(el, val) {
        const proto = Object.getPrototypeOf(el);
        const desc = Object.getOwnPropertyDescriptor(proto, "value");
        if (desc && desc.set) {
          desc.set.call(el, val);
        } else {
          el.value = val;
        }
        el.dispatchEvent(new Event("input", { bubbles: true }));
        el.dispatchEvent(new Event("change", { bubbles: true }));
      }

      if (userInputs.length > 0 && u) {
        setNativeValue(userInputs[0], u);
        filled = true;
      }
      if (passInputs.length > 0 && p) {
        setNativeValue(passInputs[0], p);
        filled = true;
      }
      return Promise.resolve({ filled });
    } catch (e) {
      return Promise.resolve({ filled: false });
    }
  }

  return undefined;
});
