import { get, writable } from "svelte/store";
import { api, type SettingsView } from "./bridge";
import { applyAppearance } from "./theme";

/** Ajustes do launcher, os mesmos em todas as telas. Cada mudança é gravada na hora. */
export const settings = writable<SettingsView | null>(null);

export async function loadSettings(): Promise<void> {
  const loaded = await api.getSettings();
  settings.set(loaded);
  applyAppearance(loaded);
}

let queue: Promise<unknown> = Promise.resolve();

/** Grava uma mudança. As gravações saem em fila, para uma não desfazer a outra. */
export function patchSettings(change: Partial<SettingsView>): Promise<void> {
  const current = get(settings);
  if (current) {
    const next = { ...current, ...change };
    settings.set(next);
    applyAppearance(next);
  }
  const save = queue.then(async () => {
    const stored = await api.saveSettings({ ...(await api.getSettings()), ...change });
    settings.set(stored);
    applyAppearance(stored);
  });
  queue = save.catch(() => undefined);
  return save;
}
