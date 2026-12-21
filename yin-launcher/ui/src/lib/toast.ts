import { writable } from "svelte/store";

export const toast = writable<{ text: string; shown: boolean }>({ text: "", shown: false });
let timer: number | undefined;

export function showToast(text: string): void {
  toast.set({ text, shown: true });
  window.clearTimeout(timer);
  timer = window.setTimeout(() => toast.set({ text, shown: false }), 2600);
}
