/**
 * Ponte entre a UI e o Rust.
 *
 * Dentro do Tauri, cada método vira um `rpc` atendido em `src-tauri/src/native.rs`. Fora do Tauri (npm run dev no navegador), usa uma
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

export type LoaderId = "fabric" | "forge" | "neoforge" | "quilt";

export interface VersionCatalogEntry {
  id: string;
  type: "release" | "snapshot" | "old_alpha" | "old_beta";
  releaseTime: string;
  popular: boolean;
}

export interface VersionCatalogView {
  versions: VersionCatalogEntry[];
  latest: { release: string; snapshot: string };
  source: "remote" | "cache" | "fallback";
}

export interface LoaderVersionsView {
  /** Da mais nova para a mais antiga. */
  versions: string[];
  recommended: string | null;
}

export type ModSort = "relevance" | "downloads" | "follows" | "updated" | "newest";

export interface ModSearchParams {
  query: string;
  /** Versão do Minecraft. Vazio para qualquer versão. */
  gameVersion?: string;
  /** Loader. Vazio para qualquer loader. */
  loader?: string;
  category?: string;
  sort?: ModSort;
  page: number;
}

export interface ModSearchPage {
  hits: ModHit[];
  totalHits: number;
  page: number;
  pageSize: number;
}

export interface ModVersionView {
  id: string;
  versionNumber: string;
  name: string;
  gameVersions: string[];
  loaders: string[];
  datePublished: string;
  /** release, beta ou alpha. */
  versionType: string;
}

export interface InstanceView {
  id: string;
  /** Yin-Client ligado ou desligado nesta instância. Sem valor, vale o ajuste do launcher. */
  useYin?: boolean;
  name: string;
  minecraftVersion: string;
  loader: "vanilla" | LoaderId;
  fabricLoaderVersion?: string;
  forgeVersionId?: string;
  neoforgeVersionId?: string;
  quiltLoaderVersion?: string;
  playtimeMinutes: number;
  lastPlayed: number | null;
  maxMemoryMb?: number;
  jvmArgs?: string[];
}

/** Skin de uma conta offline: PNG como data URL e limite de tamanho do arquivo. */
export interface SkinView {
  dataUrl: string;
  maxBytes: number;
}

export interface ModHit {
  projectId: string;
  slug: string;
  title: string;
  description: string;
  author: string;
  iconUrl: string | null;
  downloads: number;
}

export interface InstalledModView {
  projectId: string;
  title: string;
  versionNumber: string;
  fileName: string;
  /** Verdadeiro quando entrou só porque outro mod precisava dele. */
  dependency: boolean;
  iconUrl?: string | null;
  /** Falso quando o mod está desativado (não entra no jogo). */
  enabled?: boolean;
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

export type HomeSection = "stats" | "news" | "recent" | "servers";

export interface ServerStatusView {
  reachable: boolean;
  favicon: string | null;
  online: number;
  max: number;
}

export interface SettingsView {
  advancedMode: boolean;
  advancedAccepted: boolean;
  javaPath: string;
  minMemoryMb: number;
  processPriority: "normal" | "above" | "high";
  gameArgs: string;
  homeOrder: HomeSection[];
  homeHidden: HomeSection[];
  downloadConcurrency: number;
  networkTimeoutSec: number;
  retries: number;
  defaultJvmArgs: string;
  accent: "blue" | "white" | "violet" | "mono" | "ember" | "jade" | "sky" | "rose" | "ruby" | "custom";
  /** Cor escolhida quando o acento é "custom". */
  accentColor: string;
  theme: "system" | "dark" | "light";
  background: "glow" | "plain" | "image";
  backgroundImage: string;
  corners: "square" | "soft" | "round";
  font: "launcher" | "system";
  showBanners: boolean;
  gameWidth: number;
  gameHeight: number;
  fullscreen: boolean;
  defaultMemoryMb: number;
  minimizeOnPlay: boolean;
  consoleOnPlay: boolean;
  installYin: boolean;
  performanceMods: boolean;
  uiScale: number;
  reduceMotion: boolean;
  /** Ajustes do Java para o jogo travar menos. */
  smoothJava: boolean;
}

export interface ReleaseItem {
  version: string;
  title: string;
  body: string;
  date: string;
}

export interface CapeImagesView { accepted: boolean; chosen: string; images: { name: string; url: string }[] }
export interface MojangCape { id: string; name: string; active: boolean; url: string | null }

export interface CosmeticsView {
  enabled: boolean;
  settings: Record<string, string | number | boolean>;
  suspended: boolean;
  profile: string;
}

/** Uso de disco da pasta de dados do launcher. */
export interface StorageView {
  dataDir: string;
  totalBytes: number;
  items: Array<{ name: string; label: string; bytes: number }>;
}

export interface ServerView {
  favicon?: string;
  id: string;
  name: string;
  host: string;
  port: number;
  /** Entradas pelo launcher. Usado para listar os servidores mais jogados. */
  playCount?: number;
  lastPlayedAt?: number | null;
}

export interface NewsItem {
  sha: string;
  message: string;
  date: string;
}

export interface NewsResult {
  items: NewsItem[];
  error?: string;
}

export interface LauncherApi {
  getSettings(): Promise<SettingsView>;
  saveSettings(settings: SettingsView): Promise<SettingsView>;
  storageUsage(): Promise<StorageView>;
  openDataFolder(): Promise<void>;
  resetSettings(): Promise<SettingsView>;
  serverStatus(id: string): Promise<ServerStatusView>;
  yinStatus(): Promise<YinStatusView>;
  listInstances(): Promise<InstanceView[]>;
  createInstance(name: string, minecraftVersion: string, useYin: boolean): Promise<InstanceView>;
  cloneInstance(sourceId: string, name: string): Promise<InstanceView>;
  listAccounts(): Promise<AccountView[]>;
  addOfflineAccount(username: string): Promise<AccountView>;
  renameOfflineAccount(uuid: string, username: string): Promise<AccountView>;
  startMicrosoftLogin(): Promise<MsLoginStart>;
  /** Endereço da página de login, para abrir na janela. */
  startMicrosoftPageLogin(): Promise<{ url: string }>;
  removeAccount(uuid: string): Promise<void>;
  play(instanceId: string, accountUuid: string, serverId?: string, repair?: boolean): Promise<{ notes: string[] }>;
  /** Instâncias com o jogo aberto ou abrindo agora. */
  runningInstances(): Promise<string[]>;
  availableVersions(): Promise<string[]>;
  versionCatalog(): Promise<VersionCatalogView>;
  listServers(): Promise<ServerView[]>;
  addServer(name: string, address: string): Promise<ServerView>;
  removeServer(id: string): Promise<void>;
  news(): Promise<NewsResult>;
  yinOnline(): Promise<{ online: number; recorde: number } | null>;
  openSupport(): Promise<void>;
  listLoaderVersions(loader: LoaderId, minecraftVersion: string): Promise<LoaderVersionsView>;
  installFabric(instanceId: string, version?: string): Promise<InstanceView>;
  installForge(instanceId: string, version?: string): Promise<InstanceView>;
  installNeoForge(instanceId: string, version?: string): Promise<InstanceView>;
  installQuilt(instanceId: string, version?: string): Promise<InstanceView>;
  searchMods(instanceId: string, params: ModSearchParams): Promise<ModSearchPage>;
  modVersions(instanceId: string, projectId: string): Promise<ModVersionView[]>;
  installedMods(instanceId: string): Promise<InstalledModView[]>;
  installMod(instanceId: string, projectId: string, versionId?: string): Promise<InstalledModView[]>;
  removeMod(instanceId: string, projectId: string): Promise<InstalledModView[]>;
  updateMods(instanceId: string): Promise<InstalledModView[]>;
  setModEnabled(instanceId: string, projectId: string, enabled: boolean): Promise<InstalledModView[]>;
  getOfflineSkin(uuid: string): Promise<SkinView | null>;
  setOfflineSkin(uuid: string, dataBase64: string): Promise<SkinView>;
  removeOfflineSkin(uuid: string): Promise<void>;
  releases(): Promise<{ items: ReleaseItem[]; error?: string }>;
  updateInstance(instanceId: string, changes: { name?: string; maxMemoryMb?: number; jvmArgs?: string; useYin?: boolean }): Promise<InstanceView>;
  deleteInstance(instanceId: string): Promise<void>;
  openInstanceFolder(instanceId: string, sub: string): Promise<void>;
  accountSkin(uuid: string): Promise<{ dataUrl: string; slim?: boolean } | null>;
  getCosmetics(instanceId: string): Promise<CosmeticsView>;
  saveCosmetics(instanceId: string, enabled: boolean, settings: Record<string, string | number>): Promise<void>;
  capeImages(instanceId: string): Promise<CapeImagesView>;
  acceptCapeRules(instanceId: string): Promise<void>;
  addCapeImage(instanceId: string, name: string, data: string): Promise<string>;
  mojangCapes(uuid: string): Promise<MojangCape[]>;
  setMojangCape(uuid: string, capeId: string): Promise<void>;
}

declare global {
  interface Window {
    __TAURI_INTERNALS__?: unknown;
  }
}

const POPULAR = ["1.8.9", "1.16.5", "1.18.2", "1.19.4", "1.20.1", "1.20.4", "1.21", "1.21.1", "1.21.4", "1.21.6", "1.21.7", "1.21.8", "1.21.9", "1.21.10", "1.21.11", "26.1", "26.4"];

/** Chama o Rust pelo comando `rpc`. */
function rpc<T>(method: string, params: Record<string, unknown> = {}): Promise<T> {
  return invoke<T>("rpc", { method, params });
}

class TauriApi implements LauncherApi {
  getSettings() { return rpc<SettingsView>("get_settings"); }
  storageUsage() { return rpc<StorageView>("storage_usage"); }
  openDataFolder() { return rpc<void>("open_data_folder"); }
  resetSettings() { return rpc<SettingsView>("reset_settings"); }
  serverStatus(id: string) { return rpc<ServerStatusView>("server_status", { id }); }
  saveSettings(settings: SettingsView) { return rpc<SettingsView>("save_settings", { settings }); }
  yinStatus() { return rpc<YinStatusView>("yin_status"); }
  listInstances() { return rpc<InstanceView[]>("list_instances"); }
  cloneInstance(sourceId: string, name: string) { return rpc<InstanceView>("clone_instance", { sourceId, name }); }
  createInstance(name: string, minecraftVersion: string, useYin: boolean) {
    return rpc<InstanceView>("create_instance", { name, minecraftVersion, useYin });
  }
  listAccounts() { return rpc<AccountView[]>("list_accounts"); }
  addOfflineAccount(username: string) { return rpc<AccountView>("add_offline_account", { username }); }
  renameOfflineAccount(uuid: string, username: string) {
    return rpc<AccountView>("rename_offline_account", { uuid, username });
  }
  startMicrosoftLogin() { return rpc<MsLoginStart>("ms_login_start"); }
  startMicrosoftPageLogin() { return rpc<{ url: string }>("ms_browser_start"); }
  removeAccount(uuid: string) { return rpc<null>("remove_account", { uuid }).then(() => undefined); }
  play(instanceId: string, accountUuid: string, serverId?: string, repair?: boolean) {
    return rpc<{ notes: string[] }>("play", { instanceId, accountUuid, serverId, repair });
  }
  runningInstances() { return rpc<string[]>("running_instances"); }
  availableVersions() { return rpc<string[]>("available_versions"); }
  versionCatalog() { return rpc<VersionCatalogView>("version_catalog"); }
  listServers() { return rpc<ServerView[]>("list_servers"); }
  addServer(name: string, address: string) { return rpc<ServerView>("add_server", { name, address }); }
  removeServer(id: string) { return rpc<null>("remove_server", { id }).then(() => undefined); }
  news() { return rpc<NewsResult>("news"); }
  yinOnline() { return rpc<{ online: number; recorde: number } | null>("yin_online"); }
  openSupport() { return rpc<null>("open_support").then(() => undefined); }
  listLoaderVersions(loader: LoaderId, minecraftVersion: string) {
    return rpc<LoaderVersionsView>("list_loader_versions", { loader, minecraftVersion });
  }
  installFabric(instanceId: string, version?: string) { return rpc<InstanceView>("install_fabric", { instanceId, version }); }
  installForge(instanceId: string, version?: string) { return rpc<InstanceView>("install_forge", { instanceId, version }); }
  installNeoForge(instanceId: string, version?: string) { return rpc<InstanceView>("install_neoforge", { instanceId, version }); }
  installQuilt(instanceId: string, version?: string) { return rpc<InstanceView>("install_quilt", { instanceId, version }); }
  searchMods(instanceId: string, params: ModSearchParams) { return rpc<ModSearchPage>("mods_search", { instanceId, ...params }); }
  modVersions(instanceId: string, projectId: string) { return rpc<ModVersionView[]>("mods_versions", { instanceId, projectId }); }
  installedMods(instanceId: string) { return rpc<InstalledModView[]>("mods_installed", { instanceId }); }
  installMod(instanceId: string, projectId: string, versionId?: string) {
    return rpc<InstalledModView[]>("mods_install", { instanceId, projectId, versionId });
  }
  removeMod(instanceId: string, projectId: string) { return rpc<InstalledModView[]>("mods_remove", { instanceId, projectId }); }
  updateMods(instanceId: string) { return rpc<InstalledModView[]>("mods_update", { instanceId }); }
  setModEnabled(instanceId: string, projectId: string, enabled: boolean) {
    return rpc<InstalledModView[]>("mods_set_enabled", { instanceId, projectId, enabled });
  }
  getOfflineSkin(uuid: string) { return rpc<SkinView | null>("get_offline_skin", { uuid }); }
  setOfflineSkin(uuid: string, dataBase64: string) { return rpc<SkinView>("set_offline_skin", { uuid, dataBase64 }); }
  removeOfflineSkin(uuid: string) { return rpc<null>("remove_offline_skin", { uuid }).then(() => undefined); }
  releases() { return rpc<{ items: ReleaseItem[]; error?: string }>("releases"); }
  updateInstance(instanceId: string, changes: { name?: string; maxMemoryMb?: number; jvmArgs?: string; useYin?: boolean }) {
    return rpc<InstanceView>("update_instance", { instanceId, ...changes });
  }
  deleteInstance(instanceId: string) { return rpc<null>("delete_instance", { instanceId }).then(() => undefined); }
  openInstanceFolder(instanceId: string, sub: string) {
    return rpc<null>("open_instance_folder", { instanceId, sub }).then(() => undefined);
  }
  accountSkin(uuid: string) { return rpc<{ dataUrl: string; slim?: boolean } | null>("account_skin", { uuid }); }
  getCosmetics(instanceId: string) { return rpc<CosmeticsView>("get_cosmetics", { instanceId }); }
  capeImages(instanceId: string) { return rpc<CapeImagesView>("cape_images", { instanceId }); }
  acceptCapeRules(instanceId: string) { return rpc<null>("accept_cape_rules", { instanceId }).then(() => undefined); }
  addCapeImage(instanceId: string, name: string, data: string) { return rpc<string>("add_cape_image", { instanceId, name, data }); }
  mojangCapes(uuid: string) { return rpc<MojangCape[]>("mojang_capes", { uuid }); }
  setMojangCape(uuid: string, capeId: string) { return rpc<null>("set_mojang_cape", { uuid, capeId }).then(() => undefined); }
  saveCosmetics(instanceId: string, enabled: boolean, settings: Record<string, string | number>) {
    return rpc<null>("save_cosmetics", { instanceId, enabled, settings }).then(() => undefined);
  }
}

/** Janelas controladas pela casca do launcher. No navegador não há o que fazer. */
async function shell(command: "open_ms_login" | "close_ms_login" | "set_minimized", args?: Record<string, unknown>): Promise<void> {
  if (inTauri) await invoke(command, args);
}
/** Versão nova do launcher publicada, se houver. No navegador não há. */
export async function launcherUpdate(): Promise<{ version: string; auto: boolean } | null> {
  return inTauri && import.meta.env.PROD ? rpc<{ version: string; auto: boolean } | null>("launcher_update") : null;
}
export async function applyLauncherUpdate(): Promise<void> {
  if (inTauri) await invoke("apply_update");
}

/** Sem endereço, abre a página do login por código. */
export const openLoginWindow = (url?: string) => shell("open_ms_login", { url });
export const closeLoginWindow = () => shell("close_ms_login");
export const setMinimized = (minimized: boolean) => shell("set_minimized", { minimized });

/**
 * Assina os eventos do launcher (log do jogo e do launcher, progresso, jogo encerrado).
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
  downloadConcurrency: 8, networkTimeoutSec: 30, retries: 3, defaultJvmArgs: "", accent: "blue", uiScale: 100, reduceMotion: false, smoothJava: true,
  accentColor: "#22D3EE", theme: "system", background: "glow", backgroundImage: "", corners: "soft", font: "launcher",
  showBanners: true, gameWidth: 854, gameHeight: 480, fullscreen: false, defaultMemoryMb: 2048,
  minimizeOnPlay: false, consoleOnPlay: false, installYin: true, performanceMods: true,
  advancedMode: false, advancedAccepted: false, javaPath: "", minMemoryMb: 0, processPriority: "normal", gameArgs: "",
  homeOrder: ["stats", "news", "recent", "servers"], homeHidden: [],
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
  async resetSettings(): Promise<SettingsView> {
    return this.saveSettings(PREVIEW_DEFAULTS);
  }
  async serverStatus(): Promise<ServerStatusView> {
    return { reachable: false, favicon: null, online: 0, max: 0 };
  }
  async openDataFolder(): Promise<void> {
    // No navegador não há pasta para abrir.
  }
  async storageUsage(): Promise<StorageView> {
    return {
      dataDir: "Prévia no navegador",
      totalBytes: 2.1e9,
      items: [
        { name: "instances", label: "Instâncias (mundos, configs e mods)", bytes: 1.2e9 },
        { name: "assets", label: "Ativos do Minecraft (sons e texturas)", bytes: 0.6e9 },
        { name: "libraries", label: "Bibliotecas", bytes: 0.3e9 },
      ],
    };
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
    { id: "modern-1-21", name: "Mods 1.21", minecraftVersion: "1.21.1", loader: "fabric", fabricLoaderVersion: "0.20.1", playtimeMinutes: 35, lastPlayed: null },
  ];
  private accounts: AccountView[] = [{ kind: "offline", username: "Jogador", uuid: "00000000-0000-3000-8000-000000000000" }];

  async yinStatus(): Promise<YinStatusView> {
    return { kind: "unavailable", reason: "Prévia no navegador: o Yin-Client só é consultado dentro do launcher." };
  }
  async listInstances() { return [...this.instances]; }
  async cloneInstance(sourceId: string, name: string): Promise<InstanceView> {
    const source = this.instances.find((i) => i.id === sourceId);
    if (!source) throw new Error("Instância de origem não encontrada.");
    const copy: InstanceView = { ...source, id: `${Date.now()}`, name, playtimeMinutes: 0, lastPlayed: null };
    this.instances = [...this.instances, copy];
    return copy;
  }
  async createInstance(name: string, minecraftVersion: string, useYin: boolean) {
    const inst: InstanceView = {
      useYin,
      id: `${Date.now()}`, name, minecraftVersion,
      loader: minecraftVersion === "1.8.9" ? "forge" : "vanilla", playtimeMinutes: 0, lastPlayed: null,
    };
    this.instances = [...this.instances, inst];
    return inst;
  }
  async listAccounts() { return [...this.accounts]; }
  async startMicrosoftPageLogin(): Promise<{ url: string }> {
    return this.startMicrosoftLogin().then(() => ({ url: "" }));
  }
  async startMicrosoftLogin(): Promise<MsLoginStart> {
    throw new Error("O login Microsoft só funciona dentro do launcher instalado.");
  }
  async addOfflineAccount(username: string) {
    const acc: AccountView = { kind: "offline", username, uuid: `previa-${Date.now()}` };
    this.accounts = [...this.accounts, acc];
    return acc;
  }
  async renameOfflineAccount(uuid: string, username: string): Promise<AccountView> {
    const acc: AccountView = { kind: "offline", username, uuid: `previa-${username}` };
    this.accounts = this.accounts.map((a) => (a.uuid === uuid ? acc : a));
    return acc;
  }
  async removeAccount(uuid: string) { this.accounts = this.accounts.filter((a) => a.uuid !== uuid); }
  async play(): Promise<{ notes: string[] }> {
    return { notes: ["Prévia no navegador: nada foi iniciado."] };
  }
  async runningInstances(): Promise<string[]> { return []; }
  async availableVersions() { return POPULAR; }
  async versionCatalog(): Promise<VersionCatalogView> {
    return {
      versions: POPULAR.map((id) => ({ id, type: "release", releaseTime: "", popular: true })),
      latest: { release: "26.4", snapshot: "" },
      source: "fallback",
    };
  }
  private servers: ServerView[] = [{ id: "previa-1", name: "Servidor PvP", host: "pvp.exemplo.com", port: 25565 }];
  async listServers() { return [...this.servers]; }
  async addServer(name: string, address: string): Promise<ServerView> {
    const server: ServerView = { id: `previa-${Date.now()}`, name, host: address.split(":")[0] ?? address, port: 25565 };
    this.servers = [...this.servers, server];
    return server;
  }
  async removeServer(id: string) { this.servers = this.servers.filter((s) => s.id !== id); }
  async yinOnline() { return null; }
  async openSupport() { window.open("https://livepix.gg/lvmmkkj", "_blank"); }
  async news(): Promise<NewsResult> {
    return { items: [], error: "Prévia no navegador: as novidades vêm do GitHub dentro do launcher." };
  }
  async installFabric(instanceId: string): Promise<InstanceView> {
    this.instances = this.instances.map((i) => (i.id === instanceId ? { ...i, loader: "fabric", fabricLoaderVersion: "0.20.1" } : i));
    return this.instances.find((i) => i.id === instanceId)!;
  }
  async listLoaderVersions(loader: LoaderId): Promise<LoaderVersionsView> {
    const versions = loader === "forge" ? ["11.15.1.2318", "11.15.0.1656"] : loader === "neoforge" ? ["21.1.268", "21.1.267"] : ["0.20.1", "0.20.0"];
    return { versions, recommended: versions[0] ?? null };
  }
  async installNeoForge(instanceId: string): Promise<InstanceView> {
    this.instances = this.instances.map((i) => (i.id === instanceId ? { ...i, loader: "neoforge", neoforgeVersionId: "neoforge-prévia", forgeVersionId: undefined, fabricLoaderVersion: undefined } : i));
    return this.instances.find((i) => i.id === instanceId)!;
  }
  async installQuilt(instanceId: string): Promise<InstanceView> {
    this.instances = this.instances.map((i) => (i.id === instanceId ? { ...i, loader: "quilt", quiltLoaderVersion: "0.24.0", fabricLoaderVersion: undefined } : i));
    return this.instances.find((i) => i.id === instanceId)!;
  }
  async modVersions(): Promise<ModVersionView[]> {
    return [{ id: "prévia-1", versionNumber: "0.6.0", name: "Sodium 0.6.0", gameVersions: ["1.21.1"], loaders: ["fabric"], datePublished: "", versionType: "release" }];
  }
  async installForge(instanceId: string): Promise<InstanceView> {
    this.instances = this.instances.map((i) => (i.id === instanceId ? { ...i, loader: "forge", forgeVersionId: "forge-prévia", fabricLoaderVersion: undefined } : i));
    return this.instances.find((i) => i.id === instanceId)!;
  }
  private mods: Record<string, InstalledModView[]> = {};
  async searchMods(_instanceId: string, params: ModSearchParams): Promise<ModSearchPage> {
    const hits: ModHit[] = [{ projectId: "AANobbMI", slug: "sodium", title: "Sodium", description: "Otimização de renderização (prévia).", author: "prévia", iconUrl: null, downloads: 0 }];
    return { hits, totalHits: hits.length, page: params.page, pageSize: 20 };
  }
  async installedMods(instanceId: string) { return this.mods[instanceId] ?? []; }
  async installMod(instanceId: string, projectId: string): Promise<InstalledModView[]> {
    const list = [...(this.mods[instanceId] ?? []), { projectId, title: "Sodium", versionNumber: "prévia", fileName: "prévia.jar", dependency: false }];
    this.mods[instanceId] = list;
    return list;
  }
  async setModEnabled(instanceId: string, projectId: string, enabled: boolean): Promise<InstalledModView[]> {
    this.mods[instanceId] = (this.mods[instanceId] ?? []).map((m) => (m.projectId === projectId ? { ...m, enabled } : m));
    return this.mods[instanceId];
  }
  async updateMods(instanceId: string): Promise<InstalledModView[]> { return this.installedMods(instanceId); }
  async removeMod(instanceId: string, projectId: string): Promise<InstalledModView[]> {
    this.mods[instanceId] = (this.mods[instanceId] ?? []).filter((m) => m.projectId !== projectId);
    return this.mods[instanceId];
  }
  private skins: Record<string, SkinView> = {};
  async getOfflineSkin(uuid: string): Promise<SkinView | null> {
    return this.skins[uuid] ?? null;
  }
  async setOfflineSkin(uuid: string, dataBase64: string): Promise<SkinView> {
    this.skins[uuid] = { dataUrl: `data:image/png;base64,${dataBase64}`, maxBytes: 64 * 1024 };
    return this.skins[uuid];
  }
  async removeOfflineSkin(uuid: string): Promise<void> {
    delete this.skins[uuid];
  }
  async releases() {
    return {
      items: [{ version: "0.26.0", title: "Yin Client 0.26.0", date: new Date().toISOString(), body: "## Novidades\n\n- **Minimap** com seta de direção, norte e coordenadas.\n- **Waypoints** marca sozinho o lugar onde você morre.\n- **Versões novas** com os mesmos módulos da 1.8.9." }],
    };
  }
  async updateInstance(instanceId: string, changes: { name?: string; maxMemoryMb?: number; jvmArgs?: string; useYin?: boolean }) {
    this.instances = this.instances.map((i) => (i.id === instanceId
      ? { ...i, name: changes.name ?? i.name, useYin: changes.useYin ?? i.useYin, maxMemoryMb: changes.maxMemoryMb ?? i.maxMemoryMb, jvmArgs: changes.jvmArgs?.split(" ") ?? i.jvmArgs }
      : i));
    return this.instances.find((i) => i.id === instanceId)!;
  }
  async deleteInstance(instanceId: string) { this.instances = this.instances.filter((i) => i.id !== instanceId); }
  async openInstanceFolder(): Promise<void> {
    throw new Error("Abrir pastas só funciona dentro do launcher instalado.");
  }
  async accountSkin(uuid: string) { return this.skins[uuid] ?? null; }
  private cosmetics: Record<string, CosmeticsView> = {};
  async capeImages(): Promise<CapeImagesView> { return { accepted: false, chosen: "", images: [] }; }
  async acceptCapeRules(): Promise<void> {}
  async addCapeImage(_instanceId: string, name: string): Promise<string> { return name; }
  async mojangCapes(): Promise<MojangCape[]> { return []; }
  async setMojangCape(): Promise<void> {}
  async getCosmetics(instanceId: string): Promise<CosmeticsView> {
    return this.cosmetics[instanceId] ?? { enabled: false, settings: {}, suspended: false, profile: "default" };
  }
  async saveCosmetics(instanceId: string, enabled: boolean, settings: Record<string, string | number>) {
    const before = await this.getCosmetics(instanceId);
    this.cosmetics[instanceId] = { ...before, enabled, settings: { ...before.settings, ...settings } };
  }
}

export const inTauri = Boolean(window.__TAURI_INTERNALS__);

export const api: LauncherApi = inTauri ? new TauriApi() : new PreviewApi();
