/**
 * Ponte entre a UI e o núcleo.
 *
 * Dentro do Tauri, cada método vira um `rpc` para o Rust, que repassa ao processo
 * Node do núcleo (src/host). Fora do Tauri (npm run dev no navegador), usa uma
 * implementação em memória para navegar pelas telas. Ela não grava nada e não
 * autentica ninguém; serve só para ver o layout.
 */
import { invoke } from "@tauri-apps/api/core";
import { listen } from "@tauri-apps/api/event";

export interface AccountView {
  kind: "microsoft" | "offline";
  username: string;
  uuid: string;
  /** Falso quando a conta Microsoft não tem o Minecraft Java. */
  ownsGame?: boolean;
}

export interface MsLoginStart {
  userCode: string;
  verificationUri: string;
  expiresInSec: number;
}

export interface InstanceView {
  id: string;
  name: string;
  minecraftVersion: string;
  loader: "vanilla" | "forge" | "fabric";
  playtimeMinutes: number;
  lastPlayed: number | null;
}

export type YinStatusView =
  | { kind: "ok"; version: string; notes?: string }
  | { kind: "fallback"; version: string; reason: string }
  | { kind: "unavailable"; reason: string };

export interface LogEntry {
  source: "launcher" | "game-out" | "game-err";
  text: string;
  at: number;
}

export interface SettingsView {
  downloadConcurrency: number;
  networkTimeoutSec: number;
  retries: number;
  defaultJvmArgs: string;
  accent: "mono" | "ember" | "jade";
}

export interface LauncherApi {
  getSettings(): Promise<SettingsView>;
  saveSettings(settings: SettingsView): Promise<SettingsView>;
  yinStatus(): Promise<YinStatusView>;
  listInstances(): Promise<InstanceView[]>;
  createInstance(name: string, minecraftVersion: string): Promise<InstanceView>;
  listAccounts(): Promise<AccountView[]>;
  addOfflineAccount(username: string): Promise<AccountView>;
  startMicrosoftLogin(): Promise<MsLoginStart>;
  removeAccount(uuid: string): Promise<void>;
  play(instanceId: string, accountUuid: string): Promise<{ notes: string[] }>;
  availableVersions(): Promise<string[]>;
}

declare global {
  interface Window {
    __TAURI_INTERNALS__?: unknown;
  }
}

const POPULAR = ["1.8.9", "1.16.5", "1.18.2", "1.19.4", "1.20.1", "1.20.4", "1.21", "1.21.1", "1.21.4"];

/** Chama o núcleo pelo comando Rust `rpc`, que repassa para o processo Node. */
function rpc<T>(method: string, params: Record<string, unknown> = {}): Promise<T> {
  return invoke<T>("rpc", { method, params });
}

class TauriApi implements LauncherApi {
  getSettings() { return rpc<SettingsView>("get_settings"); }
  saveSettings(settings: SettingsView) { return rpc<SettingsView>("save_settings", { settings }); }
  yinStatus() { return rpc<YinStatusView>("yin_status"); }
  listInstances() { return rpc<InstanceView[]>("list_instances"); }
  createInstance(name: string, minecraftVersion: string) {
    return rpc<InstanceView>("create_instance", { name, minecraftVersion });
  }
  listAccounts() { return rpc<AccountView[]>("list_accounts"); }
  addOfflineAccount(username: string) { return rpc<AccountView>("add_offline_account", { username }); }
  startMicrosoftLogin() { return rpc<MsLoginStart>("ms_login_start"); }
  removeAccount(uuid: string) { return rpc<null>("remove_account", { uuid }).then(() => undefined); }
  play(instanceId: string, accountUuid: string) {
    return rpc<{ notes: string[] }>("play", { instanceId, accountUuid });
  }
  availableVersions() { return rpc<string[]>("available_versions"); }
}

/**
 * Assina os eventos do núcleo (log do jogo e do launcher, progresso, jogo encerrado).
 * Fora do Tauri não há eventos e a função devolve um cancelador vazio.
 */
export async function subscribeLauncherEvents(onEvent: (event: string, data: unknown) => void): Promise<() => void> {
  if (!inTauri) {
    return () => undefined;
  }
  return listen<{ event: string; data: unknown }>("launcher-event", (e) => {
    onEvent(e.payload.event, e.payload.data);
  });
}

/** Prévia no navegador: estado só em memória, sem rede e sem autenticação real. */
const PREVIEW_SETTINGS_KEY = "yin-launcher:settings";
const PREVIEW_DEFAULTS: SettingsView = {
  downloadConcurrency: 8, networkTimeoutSec: 30, retries: 3, defaultJvmArgs: "", accent: "mono",
};

class PreviewApi implements LauncherApi {
  async getSettings(): Promise<SettingsView> {
    try {
      const raw = window.localStorage.getItem(PREVIEW_SETTINGS_KEY);
      return raw ? { ...PREVIEW_DEFAULTS, ...(JSON.parse(raw) as Partial<SettingsView>) } : PREVIEW_DEFAULTS;
    } catch {
      return PREVIEW_DEFAULTS;
    }
  }
  async saveSettings(settings: SettingsView): Promise<SettingsView> {
    try {
      window.localStorage.setItem(PREVIEW_SETTINGS_KEY, JSON.stringify(settings));
    } catch {
      // Armazenamento indisponível: vale só nesta sessão.
    }
    return settings;
  }
  private instances: InstanceView[] = [
    { id: "pvp-1-8-9", name: "PvP 1.8.9", minecraftVersion: "1.8.9", loader: "forge", playtimeMinutes: 412, lastPlayed: Date.now() - 3_600_000 },
    { id: "modern-1-21", name: "Mods 1.21", minecraftVersion: "1.21.1", loader: "fabric", playtimeMinutes: 35, lastPlayed: null },
  ];
  private accounts: AccountView[] = [{ kind: "offline", username: "Jogador", uuid: "00000000-0000-3000-8000-000000000000" }];

  async yinStatus(): Promise<YinStatusView> {
    return { kind: "unavailable", reason: "Prévia no navegador: o Yin-Client só é consultado dentro do launcher." };
  }
  async listInstances() { return [...this.instances]; }
  async createInstance(name: string, minecraftVersion: string) {
    const inst: InstanceView = {
      id: `${Date.now()}`, name, minecraftVersion,
      loader: minecraftVersion === "1.8.9" ? "forge" : "vanilla", playtimeMinutes: 0, lastPlayed: null,
    };
    this.instances = [...this.instances, inst];
    return inst;
  }
  async listAccounts() { return [...this.accounts]; }
  async startMicrosoftLogin(): Promise<MsLoginStart> {
    throw new Error("O login Microsoft só funciona dentro do launcher instalado.");
  }
  async addOfflineAccount(username: string) {
    const acc: AccountView = { kind: "offline", username, uuid: `previa-${Date.now()}` };
    this.accounts = [...this.accounts, acc];
    return acc;
  }
  async removeAccount(uuid: string) { this.accounts = this.accounts.filter((a) => a.uuid !== uuid); }
  async play(): Promise<{ notes: string[] }> {
    return { notes: ["Prévia no navegador: nada foi iniciado."] };
  }
  async availableVersions() { return POPULAR; }
}

export const inTauri = Boolean(window.__TAURI_INTERNALS__);

export const api: LauncherApi = inTauri ? new TauriApi() : new PreviewApi();
