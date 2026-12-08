import { useSyncExternalStore } from "react";
import { subscribeLauncherEvents, type LogEntry } from "./bridge";

/**
 * As linhas do console são juntadas desde a abertura do launcher (não só com a tela aberta) e
 * avisadas em lotes, para um jogo falante não redesenhar a tela a cada linha.
 */
const MAX_LINES = 2000;
let lines: LogEntry[] = [];
let pending: LogEntry[] = [];
let timer: number | undefined;
let started = false;
const listeners = new Set<() => void>();

const notify = () => listeners.forEach((listener) => listener());

export function startLogs(): void {
  if (started) return;
  started = true;
  void subscribeLauncherEvents((event, data) => {
    if (event !== "log") return;
    pending.push(data as LogEntry);
    timer ??= window.setTimeout(() => {
      timer = undefined;
      lines = lines.concat(pending).slice(-MAX_LINES);
      pending = [];
      notify();
    }, 150);
  });
}

export function clearLogs(): void {
  lines = [];
  pending = [];
  notify();
}

export function useLogs(): LogEntry[] {
  return useSyncExternalStore((listener) => {
    listeners.add(listener);
    return () => listeners.delete(listener);
  }, () => lines);
}
