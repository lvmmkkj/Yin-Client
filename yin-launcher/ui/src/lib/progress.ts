import { writable } from "svelte/store";
import { subscribeLauncherEvents } from "./bridge";

/** Download em andamento (versão, assets, Java, loader). Some sozinho ao terminar ou parar. */
export interface Progress { stage: string; done: number; total: number }
export const progress = writable<Progress | null>(null);
let hide: number | undefined;

export function startProgress(): void {
  void subscribeLauncherEvents((event, data) => {
    if (event === "progress") {
      const p = data as Progress;
      progress.set(p);
      window.clearTimeout(hide);
      // Sem notícia por alguns segundos, ou completo: a barra sai.
      hide = window.setTimeout(() => progress.set(null), p.total > 0 && p.done >= p.total ? 900 : 6000);
    } else if (event === "started" || event === "exited") {
      progress.set(null);
    }
  });
}
