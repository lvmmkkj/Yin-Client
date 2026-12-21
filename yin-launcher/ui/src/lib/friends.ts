import { writable } from "svelte/store";

/**
 * Lista de amigos guardada neste computador. O Yin ainda não tem servidor de presença,
 * então não há status online: só os nicks anotados.
 */
const KEY = "yin-launcher:friends";

function read(): string[] {
  try {
    const value: unknown = JSON.parse(window.localStorage.getItem(KEY) ?? "[]");
    return Array.isArray(value) ? value.filter((v): v is string => typeof v === "string") : [];
  } catch {
    return [];
  }
}

export const friends = writable<string[]>(read());

friends.subscribe((list) => {
  try {
    window.localStorage.setItem(KEY, JSON.stringify(list));
  } catch {
    // Armazenamento indisponível: vale só nesta sessão.
  }
});
