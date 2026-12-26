import type { SettingsView } from "./bridge";

/**
 * Os temas do launcher. O `id` é o valor gravado em settings.json; o azul é o do site e o padrão.
 */
export const THEMES = [
  { id: "blue", label: "Yin Azul", accent: "#6c8cff", rgb: "108, 140, 255", glow: "rgba(108, 140, 255, 0.30)", ink: "#0b0e15" },
  { id: "white", label: "Mono", accent: "#e2e8f0", rgb: "226, 232, 240", glow: "rgba(226, 232, 240, 0.25)", ink: "#090b10" },
  { id: "sky", label: "Moonlight Cyan", accent: "#38bdf8", rgb: "56, 189, 248", glow: "rgba(56, 189, 248, 0.30)", ink: "#04121d" },
  { id: "violet", label: "Void Amethyst", accent: "#a78bfa", rgb: "167, 139, 250", glow: "rgba(167, 139, 250, 0.32)", ink: "#120826" },
  { id: "rose", label: "Crimson Eclipse", accent: "#fb7185", rgb: "251, 113, 133", glow: "rgba(251, 113, 133, 0.30)", ink: "#24060c" },
] as const;

export type ThemeId = (typeof THEMES)[number]["id"];

/** Valores antigos de acento caem no tema mais próximo. */
const OLD: Record<string, ThemeId> = { mono: "blue", jade: "sky", ember: "blue", ruby: "rose", custom: "blue" };

export function themeOf(accent: string) {
  const id = OLD[accent] ?? accent;
  return THEMES.find((t) => t.id === id) ?? THEMES[0];
}

export function applyAppearance(s: Pick<SettingsView, "accent" | "uiScale" | "reduceMotion">): void {
  const root = document.documentElement;
  const t = themeOf(s.accent);
  root.style.setProperty("--accent", t.accent);
  root.style.setProperty("--accent-rgb", t.rgb);
  root.style.setProperty("--accent-glow", t.glow);
  root.style.setProperty("--accent-ink", t.ink);
  root.dataset.motion = s.reduceMotion ? "reduced" : "normal";
  root.style.zoom = String(s.uiScale / 100);
}
