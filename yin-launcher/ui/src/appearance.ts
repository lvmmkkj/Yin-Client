import type { SettingsView } from "./bridge";

export type Appearance = Pick<SettingsView,
  "accent" | "accentColor" | "theme" | "background" | "backgroundImage" | "corners" | "font" | "showBanners" | "uiScale" | "reduceMotion">;

const prefersLight = window.matchMedia("(prefers-color-scheme: light)");
let theme: Appearance["theme"] = "system";

function applyTheme(): void {
  const light = theme === "light" || (theme === "system" && prefersLight.matches);
  document.documentElement.dataset.theme = light ? "light" : "dark";
}

// Com o tema "Sistema", acompanha a troca feita no Windows sem reabrir o launcher.
prefersLight.addEventListener("change", applyTheme);
applyTheme();

const CUSTOM_TOKENS = ["--accent", "--accent-soft", "--accent-text", "--grad", "--glow"];

/** Monta os tons do acento a partir de uma cor livre (#rrggbb). */
function customAccent(hex: string): string[] {
  const [r, g, b] = [1, 3, 5].map((i) => parseInt(hex.slice(i, i + 2), 16));
  const bright = 0.299 * r + 0.587 * g + 0.114 * b > 150;
  return [
    hex,
    `rgba(${r}, ${g}, ${b}, 0.16)`,
    bright ? "#0b0b10" : "#ffffff",
    `linear-gradient(135deg, ${hex}, color-mix(in srgb, ${hex} 68%, #14142a))`,
    `rgba(${r}, ${g}, ${b}, 0.5)`,
  ];
}

/** Aplica a aparência escolhida na janela inteira. */
export function applyAppearance(s: Appearance): void {
  const root = document.documentElement;
  theme = s.theme;
  applyTheme();

  root.dataset.accent = s.accent;
  const custom = s.accent === "custom" ? customAccent(s.accentColor) : null;
  CUSTOM_TOKENS.forEach((token, i) => {
    if (custom) {
      root.style.setProperty(token, custom[i]);
    } else {
      root.style.removeProperty(token);
    }
  });

  const image = s.background === "image" && s.backgroundImage;
  root.dataset.bg = s.background === "image" && !image ? "glow" : s.background;
  if (image) {
    root.style.setProperty("--bg-image", `url("${s.backgroundImage}")`);
  } else {
    root.style.removeProperty("--bg-image");
  }

  root.dataset.corners = s.corners;
  root.dataset.font = s.font;
  root.dataset.banners = s.showBanners ? "on" : "off";
  root.dataset.motion = s.reduceMotion ? "reduced" : "normal";
  root.style.zoom = String(s.uiScale / 100);
}
