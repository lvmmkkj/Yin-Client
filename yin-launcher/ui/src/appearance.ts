import type { SettingsView } from "./bridge";

/** Aplica aparência: acento, tamanho da interface e redução de movimento. */
export function applyAppearance(s: Pick<SettingsView, "accent" | "uiScale" | "reduceMotion">): void {
  document.documentElement.dataset.accent = s.accent;
  document.documentElement.style.zoom = String(s.uiScale / 100);
  document.documentElement.dataset.motion = s.reduceMotion ? "reduced" : "normal";
}
