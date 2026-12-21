import { writable } from "svelte/store";

export type Page = "home" | "news" | "profiles" | "versions" | "addons" | "cosmetics" | "friends" | "settings" | "accounts" | "console";

/** Tela atual e a instância que ela deve abrir, quando vier de outra tela. */
export const nav = writable<{ page: Page; instanceId: string }>({ page: "home", instanceId: "" });

export const go = (page: Page, instanceId = "") => nav.set({ page, instanceId });
