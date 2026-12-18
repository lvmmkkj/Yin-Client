import { writable } from "svelte/store";
import { api, inTauri, subscribeLauncherEvents } from "./bridge";

/**
 * Quais instâncias estão abrindo ou com o jogo aberto, para todas as telas mostrarem o mesmo
 * estado: o botão Jogar fica travado do clique até o Minecraft fechar, e não só até a janela abrir.
 */
export const running = writable<ReadonlySet<string>>(new Set());
let started = false;

const add = (id: string) => running.update((ids) => (ids.has(id) ? ids : new Set(ids).add(id)));
const remove = (id: string) => running.update((ids) => {
  if (!ids.has(id)) return ids;
  const next = new Set(ids);
  next.delete(id);
  return next;
});

export function startRunning(): void {
  if (started) return;
  started = true;
  void api.runningInstances().then((list) => running.update((ids) => new Set([...ids, ...list]))).catch(() => undefined);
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
