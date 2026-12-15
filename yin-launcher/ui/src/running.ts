import { useSyncExternalStore } from "react";
import { api, inTauri, subscribeLauncherEvents } from "./bridge";

/**
 * Quais instâncias estão abrindo ou com o jogo aberto, para todas as telas mostrarem o mesmo
 * estado: o botão Jogar fica travado do clique até o Minecraft fechar, e não só até a janela abrir.
 */
let ids: ReadonlySet<string> = new Set();
let started = false;
const listeners = new Set<() => void>();

function set(next: Set<string>): void {
  ids = next;
  listeners.forEach((listener) => listener());
}

function add(id: string): void {
  if (!ids.has(id)) set(new Set(ids).add(id));
}

function remove(id: string): void {
  if (!ids.has(id)) return;
  const next = new Set(ids);
  next.delete(id);
  set(next);
}

export function startRunning(): void {
  if (started) return;
  started = true;
  void api.runningInstances().then((list) => set(new Set([...ids, ...list]))).catch(() => undefined);
  void subscribeLauncherEvents((event, data) => {
    const id = (data as { instanceId?: unknown } | null)?.instanceId;
    if (typeof id !== "string") return;
    if (event === "started") add(id);
    else if (event === "exited") remove(id);
  });
}

/**
 * Abre o jogo marcando a instância como ocupada desde o clique. Se a abertura falhar, ela volta a
 * ficar livre; se der certo, só o evento de jogo encerrado a libera.
 */
export async function launch<T>(id: string, open: () => Promise<T>): Promise<T> {
  add(id);
  try {
    const result = await open();
    // Na prévia do navegador nada abre e nenhum evento de jogo encerrado vai chegar.
    if (!inTauri) remove(id);
    return result;
  } catch (e) {
    remove(id);
    throw e;
  }
}

export function useRunning(): ReadonlySet<string> {
  return useSyncExternalStore((listener) => {
    listeners.add(listener);
    return () => listeners.delete(listener);
  }, () => ids);
}
