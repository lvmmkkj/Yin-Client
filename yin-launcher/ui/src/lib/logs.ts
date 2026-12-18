import { writable } from "svelte/store";
import { subscribeLauncherEvents, type LogEntry } from "./bridge";

/**
 * As linhas do console são juntadas desde a abertura do launcher (não só com a tela aberta) e
 * avisadas em lotes, para um jogo falante não redesenhar a tela a cada linha.
 */
const MAX_LINES = 2000;
export const logs = writable<LogEntry[]>([]);
let pending: LogEntry[] = [];
let timer: number | undefined;
let started = false;

export function startLogs(): void {
  if (started) return;
  started = true;
  void subscribeLauncherEvents((event, data) => {
    if (event !== "log") return;
    pending.push(data as LogEntry);
    timer ??= window.setTimeout(() => {
      timer = undefined;
      const batch = pending;
      pending = [];
      logs.update((lines) => lines.concat(batch).slice(-MAX_LINES));
    }, 150);
  });
}

export function clearLogs(): void {
  pending = [];
  logs.set([]);
}
