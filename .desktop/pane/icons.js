const drawn = new Map();

function fetched(name) {
  if (!drawn.has(name)) {
    drawn.set(
      name,
      fetch(`/design/icons/${name}.svg`)
        .then((response) => (response.ok ? response.text() : ""))
        .catch(() => ""),
    );
  }
  return drawn.get(name);
}

export function icon(name) {
  const slot = document.createElement("span");
  slot.className = "slot";
  slot.dataset.icon = name;
  return slot;
}

export function fillIcons(root) {
  for (const slot of root.querySelectorAll("span.slot[data-icon]")) {
    const name = /** @type {HTMLElement} */ (slot).dataset.icon;
    void fetched(name).then((svg) => {
      if (svg && slot.isConnected) slot.outerHTML = svg.replace("<svg ", "<svg class=\"icon\" aria-hidden=\"true\" ");
    });
  }
}
