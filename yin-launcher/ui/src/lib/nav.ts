import { writable } from "svelte/store";

export type Page = "home" | "instances" | "instance" | "new" | "mods" | "news" | "cosmetics" | "accounts" | "console" | "settings";

/** Tela atual e o que ela recebe (instância aberta, instância dos cosméticos). */
export const nav = writable<{ page: Page; instanceId: string }>({ page: "home", instanceId: "" });

export const go = (page: Page, instanceId = "") => nav.set({ page, instanceId });
