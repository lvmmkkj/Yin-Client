/**
 * Ponte entre a UI e o núcleo.
 *
 * Dentro do Tauri, cada método vira um `invoke(comando, args)` para o Rust, que
 * chama o núcleo (src/core). Fora do Tauri (npm run dev no navegador), usa uma
 * implementação em memória para navegar pelas telas. Ela não grava nada e não
 * autentica ninguém; serve só para ver o layout.
 */

export interface AccountView {
  kind: "microsoft" | "offline";
  username: string;
  uuid: string;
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

export interface LauncherApi {
  yinStatus(): Promise<YinStatusView>;
  listInstances(): Promise<InstanceView[]>;
  createInstance(name: string, minecraftVersion: string): Promise<InstanceView>;
  listAccounts(): Promise<AccountView[]>;
  addOfflineAccount(username: string): Promise<AccountView>;
  removeAccount(uuid: string): Promise<void>;
  play(instanceId: string, accountUuid: string): Promise<{ notes: string[] }>;
  availableVersions(): Promise<string[]>;
}

declare global {
  interface Window {
    __TAURI_INTERNALS__?: { invoke: (cmd: string, args?: Record<string, unknown>) => Promise<unknown> };
  }
}

const POPULAR = ["1.8.9", "1.16.5", "1.18.2", "1.19.4", "1.20.1", "1.20.4", "1.21", "1.21.1", "1.21.4"];

class TauriApi implements LauncherApi {
  constructor(private readonly invoke: NonNullable<Window["__TAURI_INTERNALS__"]>["invoke"]) {}
  yinStatus() { return this.invoke("yin_status") as Promise<YinStatusView>; }
  listInstances() { return this.invoke("list_instances") as Promise<InstanceView[]>; }
  createInstance(name: string, minecraftVersion: string) {
    return this.invoke("create_instance", { name, minecraftVersion }) as Promise<InstanceView>;
  }
  listAccounts() { return this.invoke("list_accounts") as Promise<AccountView[]>; }
  addOfflineAccount(username: string) { return this.invoke("add_offline_account", { username }) as Promise<AccountView>; }
  removeAccount(uuid: string) { return this.invoke("remove_account", { uuid }).then(() => undefined); }
  play(instanceId: string, accountUuid: string) {
    return this.invoke("play", { instanceId, accountUuid }) as Promise<{ notes: string[] }>;
  }
  availableVersions() { return this.invoke("available_versions") as Promise<string[]>; }
}

/** Prévia no navegador: estado só em memória, sem rede e sem autenticação real. */
class PreviewApi implements LauncherApi {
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

export const api: LauncherApi = window.__TAURI_INTERNALS__
  ? new TauriApi(window.__TAURI_INTERNALS__.invoke)
  : new PreviewApi();

export const inTauri = Boolean(window.__TAURI_INTERNALS__);
