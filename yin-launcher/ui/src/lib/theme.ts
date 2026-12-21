import type { SettingsView } from "./bridge";

/**
 * Os 4 temas dos protótipos. O `id` é o valor gravado em settings.json, que já existia:
 * mono, sky (ciano), violet (ametista) e rose (carmesim).
 */
export const THEMES = [
  { id: "mono", label: "Yin Mono", accent: "#e2e8f0", rgb: "226, 232, 240", glow: "rgba(226, 232, 240, 0.25)", ink: "#090b10" },
  { id: "sky", label: "Moonlight Cyan", accent: "#38bdf8", rgb: "56, 189, 248", glow: "rgba(56, 189, 248, 0.30)", ink: "#04121d" },
  { id: "violet", label: "Void Amethyst", accent: "#a78bfa", rgb: "167, 139, 250", glow: "rgba(167, 139, 250, 0.32)", ink: "#120826" },
  { id: "rose", label: "Crimson Eclipse", accent: "#fb7185", rgb: "251, 113, 133", glow: "rgba(251, 113, 133, 0.30)", ink: "#24060c" },
] as const;

export type ThemeId = (typeof THEMES)[number]["id"];

/** Valores antigos de acento caem no tema mais próximo. */
const OLD: Record<string, ThemeId> = { jade: "sky", ember: "mono", ruby: "rose", custom: "mono" };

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
