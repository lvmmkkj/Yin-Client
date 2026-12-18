/**
 * Processo auxiliar do núcleo. O Rust (src-tauri) inicia este script com `node`
 * e troca mensagens JSON, uma por linha, pelo stdin/stdout:
 *
 *   entrada:  {"id": 1, "method": "list_instances", "params": {}}
 *   resposta: {"id": 1, "result": ...}   ou   {"id": 1, "error": "mensagem"}
 *   evento:   {"event": "log", "data": {...}}   (sem id)
 *
 * Nada aqui deve escrever em stdout fora desse protocolo: use `send`.
 */
import { createInterface } from "node:readline";
import { spawn } from "node:child_process";
import { promises as fs } from "node:fs";
import os from "node:os";
import path from "node:path";
import { fileURLToPath } from "node:url";
import { downloadLauncherUpdate, findLauncherUpdate } from "../core/launcherUpdate.js";
import { YinClientConnector } from "../core/yinClient.js";
import { createOfflineAccount, validateOfflineUsername } from "../core/offline.js";
import { MAX_SKIN_BYTES, moveSkin, readSkin, removeSkin, validateSkinPng, writeSkin } from "../core/skins.js";
import { parseServerAddress } from "../core/servers.js";
import { pingServer } from "../core/serverPing.js";
import { fetchLatestFabricLoader, loadFabricProfile } from "../core/fabric.js";
import { installNeoForge, listLoaderVersions, loadQuiltProfile, type LoaderId } from "../core/loaders.js";
import { fetchRecommendedForge, installForge } from "../core/forge.js";
import { requiredJavaMajor } from "../core/java.js";
import { findJavaForMajor } from "../core/session.js";
import {
  downloadModFile,
  fetchProjectInfo,
  setModFileEnabled,
  fetchModVersion,
  findModVersion,
  listModVersions,
  pickModFile,
  readInstalledMods,
  findSameModFile,
  removeModFile,
  searchMods,
  writeInstalledMods,
  type InstalledMod,
  type ModSort,
} from "../core/modrinth.js";
import { protectSecret, unprotectSecret } from "../core/secrets.js";
import { playInstance } from "../core/session.js";
import { readCosmetics, writeCosmetics } from "../core/cosmetics.js";
import { defaultSkin, fetchMojangSkin } from "../core/mojangSkin.js";
import { withSmoothFlags } from "../core/jvm.js";
import { loadVersionCatalog, POPULAR_VERSIONS } from "../core/versions.js";
import {
  AUTH_MESSAGES,
  AuthError,
  completeMinecraftLogin,
  pollDeviceToken,
  startDeviceCode, startBrowserLogin, type BrowserLogin,
  type DeviceCodePrompt,
} from "../core/microsoftAuth.js";
import type { Account, InstanceConfig, LogLine, MicrosoftAccount, OfflineAccount, ProgressEvent } from "../core/types.js";

/** Instância como o launcher guarda em disco (inclui os campos de exibição). */
interface StoredInstance extends InstanceConfig {
  loader: "vanilla" | LoaderId;
  playtimeMinutes: number;
  lastPlayed: number | null;
}

const DATA_DIR = process.env.YIN_DATA_DIR ?? path.join(process.env.APPDATA ?? os.homedir(), "YinLauncher");
const INSTANCES_FILE = path.join(DATA_DIR, "instances.json");
const ACCOUNTS_FILE = path.join(DATA_DIR, "accounts.json");
const SETTINGS_FILE = path.join(DATA_DIR, "settings.json");
const VERSION_RE = /^(?!.*\.\.)[a-zA-Z0-9][a-zA-Z0-9._-]{0,63}$/;

/** Abre a pasta no gerenciador de arquivos do sistema. */
function openFolder(folder: string): void {
  const opener = process.platform === "win32" ? "explorer.exe" : process.platform === "darwin" ? "open" : "xdg-open";
  spawn(opener, [folder], { detached: true, stdio: "ignore" }).unref();
}

const HOME_SECTIONS = ["stats", "news", "recent", "servers"] as const;
type HomeSection = (typeof HOME_SECTIONS)[number];

const ACCENTS = ["violet", "mono", "ember", "jade", "sky", "rose", "ruby", "custom"] as const;

/** Ajustes globais do launcher. Valores fora da faixa são limitados ao salvar. */
interface Settings {
  downloadConcurrency: number;
  networkTimeoutSec: number;
  retries: number;
  defaultJvmArgs: string;
  accent: (typeof ACCENTS)[number];
  /** Cor escolhida quando o acento é "custom". */
  accentColor: string;
  theme: "system" | "dark" | "light";
  background: "glow" | "plain" | "image";
  /** Imagem de fundo escolhida, como data URL. */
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
  /** Tamanho da interface em porcentagem (90 a 150). */
  uiScale: number;
  /** Reduz animações e transições da interface. */
  reduceMotion: boolean;
  /** Ajustes do Java para o jogo travar menos. */
  smoothJava: boolean;
  /** As opções avançadas só valem com este modo ligado. */
  advancedMode: boolean;
  /** O aviso do modo avançado já foi aceito. */
  advancedAccepted: boolean;
  javaPath: string;
  /** 0 deixa o valor da instância. */
  minMemoryMb: number;
  processPriority: "normal" | "above" | "high";
  gameArgs: string;
  /** Ordem e seções escondidas da tela inicial. */
  homeOrder: HomeSection[];
  homeHidden: HomeSection[];
}

const DEFAULT_SETTINGS: Settings = {
  uiScale: 100,
  reduceMotion: false,
  smoothJava: true,
  downloadConcurrency: 8,
  networkTimeoutSec: 30,
  retries: 3,
  defaultJvmArgs: "",
  accent: "mono",
  accentColor: "#E2E8F0",
  theme: "system",
  background: "glow",
  backgroundImage: "",
  corners: "soft",
  font: "launcher",
  showBanners: true,
  gameWidth: 854,
  gameHeight: 480,
  fullscreen: false,
  defaultMemoryMb: 2048,
  minimizeOnPlay: false,
  consoleOnPlay: false,
  installYin: true,
  performanceMods: true,
  advancedMode: false,
  advancedAccepted: false,
  javaPath: "",
  minMemoryMb: 0,
  processPriority: "normal",
  gameArgs: "",
  homeOrder: [...HOME_SECTIONS],
  homeHidden: [],
};

function sections(value: unknown): HomeSection[] {
  return Array.isArray(value) ? [...new Set(value.filter((v): v is HomeSection => HOME_SECTIONS.includes(v as HomeSection)))] : [];
}

function oneOf<T extends string>(value: unknown, options: readonly T[], fallback: T): T {
  return options.includes(value as T) ? (value as T) : fallback;
}

function clampInt(value: unknown, min: number, max: number, fallback: number): number {
  const n = typeof value === "number" && Number.isFinite(value) ? Math.round(value) : fallback;
  return Math.min(max, Math.max(min, n));
}

/** Soma o tamanho dos arquivos de uma pasta, recursivamente. Erros de leitura são ignorados. */
async function directorySize(dir: string): Promise<number> {
  const entries = await fs.readdir(dir, { withFileTypes: true }).catch(() => []);
  let total = 0;
  // Em blocos: bem mais rápido que um por vez, sem abrir milhares de arquivos de uma só vez.
  for (let i = 0; i < entries.length; i += 32) {
    const sizes = await Promise.all(entries.slice(i, i + 32).map(async (entry) => {
      const full = path.join(dir, entry.name);
      if (entry.isDirectory()) return directorySize(full);
      return (await fs.stat(full).catch(() => null))?.size ?? 0;
    }));
    total += sizes.reduce((sum, size) => sum + size, 0);
  }
  return total;
}

function sanitizeSettings(raw: Partial<Settings>): Settings {
  return {
    downloadConcurrency: clampInt(raw.downloadConcurrency, 1, 32, DEFAULT_SETTINGS.downloadConcurrency),
    networkTimeoutSec: clampInt(raw.networkTimeoutSec, 5, 120, DEFAULT_SETTINGS.networkTimeoutSec),
    retries: clampInt(raw.retries, 0, 10, DEFAULT_SETTINGS.retries),
    defaultJvmArgs: typeof raw.defaultJvmArgs === "string" ? raw.defaultJvmArgs.slice(0, 500) : "",
    accent: oneOf(raw.accent, ACCENTS, DEFAULT_SETTINGS.accent),
    accentColor: /^#[0-9a-f]{6}$/i.test(raw.accentColor ?? "") ? raw.accentColor! : DEFAULT_SETTINGS.accentColor,
    theme: oneOf(raw.theme, ["system", "dark", "light"] as const, "system"),
    background: oneOf(raw.background, ["glow", "plain", "image"] as const, "glow"),
    backgroundImage: /^data:image\/jpeg;base64,[A-Za-z0-9+/=]{1,3000000}$/.test(raw.backgroundImage ?? "") ? raw.backgroundImage! : "",
    corners: oneOf(raw.corners, ["square", "soft", "round"] as const, "soft"),
    font: oneOf(raw.font, ["launcher", "system"] as const, "launcher"),
    showBanners: raw.showBanners !== false,
    gameWidth: clampInt(raw.gameWidth, 640, 7680, DEFAULT_SETTINGS.gameWidth),
    gameHeight: clampInt(raw.gameHeight, 360, 4320, DEFAULT_SETTINGS.gameHeight),
    fullscreen: raw.fullscreen === true,
    defaultMemoryMb: clampInt(raw.defaultMemoryMb, 1024, 32768, DEFAULT_SETTINGS.defaultMemoryMb),
    minimizeOnPlay: raw.minimizeOnPlay === true,
    consoleOnPlay: raw.consoleOnPlay === true,
    installYin: raw.installYin !== false,
    performanceMods: raw.performanceMods !== false,
    // Quem já usava argumentos próprios continua com eles valendo.
    advancedMode: raw.advancedMode ?? Boolean(String(raw.defaultJvmArgs ?? "").trim()),
    advancedAccepted: raw.advancedAccepted === true,
    javaPath: typeof raw.javaPath === "string" ? raw.javaPath.trim().slice(0, 500) : "",
    minMemoryMb: clampInt(raw.minMemoryMb, 0, 32768, 0),
    processPriority: oneOf(raw.processPriority, ["normal", "above", "high"] as const, "normal"),
    gameArgs: typeof raw.gameArgs === "string" ? raw.gameArgs.slice(0, 500) : "",
    // Seções novas entram no fim da ordem de quem já tinha uma salva.
    homeOrder: [...new Set([...sections(raw.homeOrder), ...HOME_SECTIONS])],
    homeHidden: sections(raw.homeHidden),
    uiScale: clampInt(raw.uiScale, 90, 150, DEFAULT_SETTINGS.uiScale),
    reduceMotion: raw.reduceMotion === true,
    smoothJava: raw.smoothJava !== false,
  };
}

async function readSettings(): Promise<Settings> {
  return sanitizeSettings(await readJson<Partial<Settings>>(SETTINGS_FILE, {}));
}

function send(message: Record<string, unknown>): void {
  process.stdout.write(`${JSON.stringify(message)}\n`);
}

async function readJson<T>(file: string, fallback: T): Promise<T> {
  try {
    return JSON.parse(await fs.readFile(file, "utf8")) as T;
  } catch (error) {
    if ((error as NodeJS.ErrnoException).code === "ENOENT") {
      return fallback;
    }
    throw error;
  }
}

/** Grava em arquivo temporário e troca o nome no fim, para não deixar JSON pela metade. */
async function writeJson(file: string, value: unknown): Promise<void> {
  await fs.mkdir(path.dirname(file), { recursive: true });
  const tmp = `${file}.tmp`;
  await fs.writeFile(tmp, JSON.stringify(value, null, 2), "utf8");
  await fs.rename(tmp, file);
}

/**
 * Trava as alterações de arquivo: cada leitura-modificação-escrita roda depois da
 * anterior, para dois pedidos simultâneos não sobrescreverem um ao outro.
 */
let storeQueue: Promise<unknown> = Promise.resolve();
function locked<T>(task: () => Promise<T>): Promise<T> {
  const run = storeQueue.then(task, task);
  storeQueue = run.catch(() => undefined);
  return run;
}

const readInstances = () => readJson<StoredInstance[]>(INSTANCES_FILE, []);
const readAccounts = () => readJson<OfflineAccount[]>(ACCOUNTS_FILE, []);

const SERVERS_FILE = path.join(DATA_DIR, "servers.json");
/** Servidor favorito salvo pelo usuário. */
interface StoredServer {
  favicon?: string;
  id: string;
  name: string;
  host: string;
  port: number;
  /** Quantas vezes o jogador entrou nele pelo launcher. Define a lista de favoritos automáticos. */
  playCount?: number;
  lastPlayedAt?: number | null;
}
const readServers = () => readJson<StoredServer[]>(SERVERS_FILE, []);

/** Pastas que não são copiadas ao duplicar uma instância: mundos, logs e capturas são da instância original. */
const SORTS = ["relevance", "downloads", "follows", "updated", "newest"];

const CLONE_SKIP = new Set(["saves", "logs", "crash-reports", "screenshots"]);

function updateServers<T>(change: (list: StoredServer[]) => T | Promise<T>): Promise<T> {
  return locked(async () => {
    const list = await readServers();
    const result = await change(list);
    await writeJson(SERVERS_FILE, list);
    return result;
  });
}

/** Jogadores do Yin online agora, contados pelo servidor do client; guardado por 1 minuto. */
const ONLINE_URL = "https://yinclient.discloud.dev/status";
const ONLINE_TTL_MS = 60 * 1000;
let onlineCache: { at: number; value: { online: number; recorde: number } } | null = null;

async function loadOnline(): Promise<{ online: number; recorde: number }> {
  if (onlineCache && Date.now() - onlineCache.at < ONLINE_TTL_MS) {
    return onlineCache.value;
  }
  const response = await fetch(ONLINE_URL, { headers: { "User-Agent": "YinLauncher" }, signal: AbortSignal.timeout(6000) });
  if (!response.ok) {
    throw new Error(`O servidor respondeu ${response.status}.`);
  }
  const data = (await response.json()) as { online?: unknown; recorde?: unknown };
  const value = { online: Number(data.online) || 0, recorde: Number(data.recorde) || 0 };
  onlineCache = { at: Date.now(), value };
  return value;
}

/** Página de apoio ao desenvolvedor; endereço fixo, a interface não escolhe outro. */
const SUPPORT_URL = "https://livepix.gg/lvmmkkj";

/** Novidades: commits recentes da pasta yin-launcher no GitHub, guardados por 10 minutos. */
const NEWS_URL = "https://api.github.com/repos/lvmmkkj/Yin-Client/commits?path=yin-launcher&per_page=15";
const NEWS_TTL_MS = 10 * 60 * 1000;
let newsCache: { at: number; items: NewsItem[] } | null = null;

interface NewsItem {
  sha: string;
  message: string;
  date: string;
}

async function loadNews(): Promise<NewsItem[]> {
  if (newsCache && Date.now() - newsCache.at < NEWS_TTL_MS) {
    return newsCache.items;
  }
  const response = await fetch(NEWS_URL, {
    headers: { Accept: "application/vnd.github+json", "User-Agent": "YinLauncher" },
    signal: AbortSignal.timeout(8000),
  });
  if (!response.ok) {
    throw new Error(`GitHub respondeu ${response.status}.`);
  }
  const commits = (await response.json()) as Array<{ sha: string; commit: { message: string; committer: { date: string } } }>;
  const items = commits.map((c) => ({
    sha: c.sha.slice(0, 7),
    message: c.commit.message.split("\n")[0] ?? "",
    date: c.commit.committer.date,
  }));
  newsCache = { at: Date.now(), items };
  return items;
}
/** Versões publicadas do Yin Client, com as notas de cada uma. */
const RELEASES_URL = "https://api.github.com/repos/lvmmkkj/Yin-Client/releases?per_page=10";
let releasesCache: { at: number; items: ReleaseItem[] } | null = null;

interface ReleaseItem {
  version: string;
  title: string;
  body: string;
  date: string;
}

async function loadReleases(): Promise<ReleaseItem[]> {
  if (releasesCache && Date.now() - releasesCache.at < NEWS_TTL_MS) {
    return releasesCache.items;
  }
  const response = await fetch(RELEASES_URL, {
    headers: { Accept: "application/vnd.github+json", "User-Agent": "YinLauncher" },
    signal: AbortSignal.timeout(8000),
  });
  if (!response.ok) {
    throw new Error(`GitHub respondeu ${response.status}.`);
  }
  const releases = (await response.json()) as Array<{ tag_name: string; name: string | null; body: string | null; published_at: string }>;
  const items = releases.map((r) => ({
    version: r.tag_name.replace(/^v/, ""),
    title: r.name || r.tag_name,
    body: r.body ?? "",
    date: r.published_at,
  }));
  releasesCache = { at: Date.now(), items };
  return items;
}

/** Instâncias com o jogo aberto agora: não podem ser apagadas nem ter o perfil trocado por fora. */
const running = new Set<string>();
/** Instâncias baixando arquivos para abrir: um segundo clique em Jogar não abre outra janela. */
const starting = new Set<string>();

function requireClosed(instanceId: string): void {
  if (running.has(instanceId)) {
    throw new Error("Feche o Minecraft desta instância antes de fazer isso.");
  }
}

/** Contas Microsoft guardam tokens: o arquivo fica só na pasta de dados do usuário e nunca vai para a interface. */
const MS_ACCOUNTS_FILE = path.join(DATA_DIR, "accounts-microsoft.json");

/** Registro em disco: dados públicos da conta e os tokens cifrados em `secret` (DPAPI no Windows). */
interface StoredMsAccount {
  kind: "microsoft";
  username: string;
  uuid: string;
  ownsGame: boolean;
  expiresAt: number;
  secret: string;
}

/** Lê só os dados públicos (sem decifrar nada). Usado pela lista de contas. */
async function readMsMeta(): Promise<Array<Pick<MicrosoftAccount, "kind" | "username" | "uuid" | "ownsGame">>> {
  const records = await readJson<Array<Partial<StoredMsAccount> & Partial<MicrosoftAccount>>>(MS_ACCOUNTS_FILE, []);
  return records.map((r) => ({
    kind: "microsoft" as const,
    username: String(r.username),
    uuid: String(r.uuid),
    ownsGame: r.ownsGame !== false,
  }));
}

/** Lê as contas com os tokens decifrados. Registros antigos (tokens em texto) são aceitos e regravados cifrados. */
async function readMsAccounts(): Promise<MicrosoftAccount[]> {
  const records = await readJson<Array<Partial<StoredMsAccount> & Partial<MicrosoftAccount>>>(MS_ACCOUNTS_FILE, []);
  const accounts: MicrosoftAccount[] = [];
  for (const r of records) {
    if (typeof r.secret === "string") {
      const tokens = JSON.parse(await unprotectSecret(r.secret)) as { accessToken: string; refreshToken: string };
      accounts.push({
        kind: "microsoft",
        username: String(r.username),
        uuid: String(r.uuid),
        ownsGame: r.ownsGame !== false,
        expiresAt: Number(r.expiresAt),
        accessToken: tokens.accessToken,
        refreshToken: tokens.refreshToken,
      });
    } else if (typeof r.accessToken === "string") {
      accounts.push(r as MicrosoftAccount);
    }
  }
  return accounts;
}

/** Cifra os tokens de cada conta antes de gravar no disco. */
async function writeMsAccounts(accounts: MicrosoftAccount[]): Promise<void> {
  const records: StoredMsAccount[] = [];
  for (const a of accounts) {
    records.push({
      kind: "microsoft",
      username: a.username,
      uuid: a.uuid,
      ownsGame: a.ownsGame,
      expiresAt: a.expiresAt,
      secret: await protectSecret(JSON.stringify({ accessToken: a.accessToken, refreshToken: a.refreshToken })),
    });
  }
  await writeJson(MS_ACCOUNTS_FILE, records);
}

function updateMsAccounts<T>(change: (list: MicrosoftAccount[]) => T | Promise<T>): Promise<T> {
  return locked(async () => {
    const list = await readMsAccounts();
    const result = await change(list);
    await writeMsAccounts(list);
    return result;
  });
}

let msLogin: Promise<DeviceCodePrompt> | null = null;
let msBrowserLogin: BrowserLogin | null = null;

/** Com os tokens da Microsoft em mãos, entra no Minecraft, guarda a conta e avisa a interface. */
async function finishMsLogin(pending: Promise<{ access_token: string; refresh_token: string }>): Promise<void> {
  try {
    const tokens = await pending;
    const account = await completeMinecraftLogin(tokens.access_token, tokens.refresh_token);
    await updateMsAccounts((list) => {
      const index = list.findIndex((a) => a.uuid === account.uuid);
      if (index >= 0) {
        list[index] = account;
      } else {
        list.push(account);
      }
    });
    send({ event: "ms-login", data: { status: "ok", username: account.username, ownsGame: account.ownsGame } });
  } catch (error) {
    const message = error instanceof AuthError || error instanceof Error ? error.message : AUTH_MESSAGES.UNKNOWN;
    send({ event: "ms-login", data: { status: "error", message } });
  }
}

function updateInstances<T>(change: (list: StoredInstance[]) => T | Promise<T>): Promise<T> {
  return locked(async () => {
    const list = await readInstances();
    const result = await change(list);
    await writeJson(INSTANCES_FILE, list);
    return result;
  });
}

function updateAccounts<T>(change: (list: OfflineAccount[]) => T | Promise<T>): Promise<T> {
  return locked(async () => {
    const list = await readAccounts();
    const result = await change(list);
    await writeJson(ACCOUNTS_FILE, list);
    return result;
  });
}

function requireString(params: Record<string, unknown>, key: string): string {
  const value = params[key];
  if (typeof value !== "string" || value.trim() === "") {
    throw new Error(`Campo obrigatório ausente: ${key}`);
  }
  return value.trim();
}

/** Instância pelo id (fora da fila de gravação, para leitura antes de instalar). */
async function findInstance(instanceId: string): Promise<StoredInstance> {
  const instance = (await readInstances()).find((i) => i.id === instanceId);
  if (!instance) {
    throw new Error("Instância não encontrada.");
  }
  return instance;
}

function findStored(list: StoredInstance[], instanceId: string): StoredInstance {
  const stored = list.find((i) => i.id === instanceId);
  if (!stored) {
    throw new Error("Instância não encontrada.");
  }
  return stored;
}

function optionalString(params: Record<string, unknown>, key: string): string | undefined {
  const value = params[key];
  return typeof value === "string" && value.trim() !== "" ? value.trim() : undefined;
}

function isLoaderId(value: string): value is LoaderId {
  return value === "fabric" || value === "forge" || value === "neoforge" || value === "quilt";
}

/** Troca o loader da instância: limpa os campos dos outros loaders e grava o novo. */
function setLoader(instance: StoredInstance, loader: LoaderId, fields: Partial<StoredInstance>): void {
  delete instance.fabricLoaderVersion;
  delete instance.forgeVersionId;
  delete instance.neoforgeVersionId;
  delete instance.quiltLoaderVersion;
  Object.assign(instance, fields);
  instance.loader = loader;
}

/** Log, configurações e Java para rodar um instalador de loader. */
async function installContext(instance: StoredInstance) {
  const settings = await readSettings();
  const log = (text: string): void => send({ event: "log", data: { source: "launcher", text, at: Date.now() } });
  const javaPath = await findJavaForMajor(instance, requiredJavaMajor(instance.minecraftVersion), DATA_DIR, log);
  return { settings, log, javaPath };
}

/** Instância com um loader de mods instalado (Fabric ou Forge). Mods só funcionam com um deles. */
async function requireModdedInstance(instanceId: string): Promise<{ instance: StoredInstance; loader: LoaderId }> {
  const instance = await findInstance(instanceId);
  const loader = instanceLoader(instance);
  if (!loader) {
    throw new Error("Instale um loader (Fabric, Forge, NeoForge ou Quilt) nesta instância antes de adicionar mods.");
  }
  return { instance, loader };
}

/** Loader de mods instalado na instância, ou null se ela não tiver nenhum. */
function instanceLoader(instance: StoredInstance): LoaderId | null {
  if (instance.fabricLoaderVersion) return "fabric";
  if (instance.quiltLoaderVersion) return "quilt";
  if (instance.neoforgeVersionId) return "neoforge";
  if (instance.forgeVersionId) return "forge";
  return null;
}

/** Fila própria para mods: um download longo não trava a gravação de instâncias e contas. */
let modsQueue: Promise<unknown> = Promise.resolve();
function lockedMods<T>(task: () => Promise<T>): Promise<T> {
  const run = modsQueue.then(task, task);
  modsQueue = run.catch(() => undefined);
  return run;
}

/** Versão deste launcher, do package.json que vai junto no app. */
async function launcherVersion(): Promise<string> {
  const pkg = await readJson<{ version?: string }>(fileURLToPath(new URL("../../package.json", import.meta.url)), {});
  return pkg.version ?? "0.0.0";
}

/** Prepara os arquivos e abre o jogo; `play` cuida de não abrir duas vezes a mesma instância. */
async function startGame(params: Record<string, unknown>, instanceId: string): Promise<{ notes: string[] }> {
  const accountUuid = requireString(params, "accountUuid");
  const instance = (await readInstances()).find((i) => i.id === instanceId);
  if (!instance) {
    throw new Error("Instância não encontrada.");
  }
  let server: { host: string; port: number } | undefined;
  if (typeof params.serverId === "string" && params.serverId !== "") {
    const saved = (await readServers()).find((s) => s.id === params.serverId);
    if (!saved) {
      throw new Error("Servidor não encontrado.");
    }
    server = { host: saved.host, port: saved.port };
    // Conta a entrada no servidor para montar a lista dos mais jogados.
    await updateServers((list) => {
      const target = list.find((s) => s.id === saved.id);
      if (target) {
        target.playCount = (target.playCount ?? 0) + 1;
        target.lastPlayedAt = Date.now();
      }
    });
  }
  const account: Account | undefined =
    (await readMsAccounts()).find((a) => a.uuid === accountUuid) ??
    (await readAccounts()).find((a) => a.uuid === accountUuid);
  if (!account) {
    throw new Error("Conta não encontrada.");
  }
  if (account.kind === "microsoft" && !account.ownsGame) {
    throw new Error("Esta conta Microsoft não possui o Minecraft Java Edition.");
  }

  const settings = await readSettings();
  const startedAt = Date.now();
  const session = await playInstance({
    dataDir: DATA_DIR,
    account,
    instance,
    yin: new YinClientConnector(),
    installYin: instance.useYin ?? settings.installYin,
    removeYin: instance.useYin === false,
    performanceMods: settings.performanceMods,
    window: { width: settings.gameWidth, height: settings.gameHeight, fullscreen: settings.fullscreen },
    downloads: {
      concurrency: settings.downloadConcurrency,
      retries: settings.retries,
      timeoutMs: settings.networkTimeoutSec * 1000,
    },
    defaultJvmArgs: withSmoothFlags(
      [...(settings.advancedMode ? settings.defaultJvmArgs.split(/\s+/).filter(Boolean) : []), ...instance.jvmArgs],
      settings.smoothJava,
    ).filter((arg) => !instance.jvmArgs.includes(arg)),
    server,
    advanced: settings.advancedMode
      ? {
          javaPath: settings.javaPath,
          minMemoryMb: settings.minMemoryMb,
          priority: settings.processPriority,
          gameArgs: settings.gameArgs.split(/\s+/).filter(Boolean),
        }
      : undefined,
    onLog: (line: LogLine) => send({ event: "log", data: line }),
    onProgress: (p: ProgressEvent) => send({ event: "progress", data: p }),
  });

  // Se o token Microsoft foi renovado para jogar, guarda o novo (o refresh token gira a cada uso).
  if (session.account.kind === "microsoft") {
    const renewed = session.account;
    await updateMsAccounts((list) => {
      const index = list.findIndex((a) => a.uuid === renewed.uuid);
      if (index >= 0) {
        list[index] = renewed;
      }
    });
  }

  await updateInstances((list) => {
    const stored = list.find((i) => i.id === instanceId);
    if (stored) {
      stored.lastPlayed = startedAt;
    }
  });

  running.add(instanceId);
  send({ event: "started", data: { instanceId } });
  session.handle.exited.then(async (code) => {
    running.delete(instanceId);
    const minutes = Math.max(0, Math.round((Date.now() - startedAt) / 60_000));
    await updateInstances((list) => {
      const done = list.find((i) => i.id === instanceId);
      if (done) {
        done.playtimeMinutes += minutes;
      }
    });
    send({ event: "log", data: { source: "launcher", text: `Jogo encerrado (código ${code}).`, at: Date.now() } });
    send({ event: "exited", data: { instanceId, code } });
  });

  return { notes: session.notes };
}

const methods: Record<string, (params: Record<string, unknown>) => Promise<unknown>> = {
  /** Há instalador mais novo publicado? `auto` é falso se esta versão já foi tentada e não ficou. */
  async launcher_update() {
    const update = await findLauncherUpdate(await launcherVersion()).catch(() => null);
    if (!update) return null;
    const tried = await readJson<{ version?: string }>(path.join(DATA_DIR, "updates", "tentativa.json"), {});
    return { version: update.version, auto: tried.version !== update.version };
  },

  async download_launcher_update() {
    if (running.size > 0) {
      throw new Error("Feche o jogo antes de atualizar o launcher.");
    }
    const update = await findLauncherUpdate(await launcherVersion());
    if (!update) {
      throw new Error("Não há versão nova do launcher.");
    }
    const dir = path.join(DATA_DIR, "updates");
    const installer = await downloadLauncherUpdate(update, dir);
    await writeJson(path.join(dir, "tentativa.json"), { version: update.version });
    return installer;
  },

  async yin_status() {
    const status = await new YinClientConnector().loadManifest();
    if (status.kind === "ok") {
      return { kind: "ok", version: status.manifest.version, notes: status.manifest.notes };
    }
    if (status.kind === "fallback") {
      return { kind: "fallback", version: status.manifest.version, reason: status.reason };
    }
    return { kind: "unavailable", reason: status.reason };
  },

  async available_versions() {
    const catalog = await loadVersionCatalog(path.join(DATA_DIR, "cache"));
    const releases = catalog.versions.filter((v) => v.type === "release").map((v) => v.id);
    return releases.length > 0 ? releases : [...POPULAR_VERSIONS];
  },

  async version_catalog() {
    return loadVersionCatalog(path.join(DATA_DIR, "cache"));
  },

  /** Volta todos os ajustes do launcher ao padrão. Contas e instâncias não mudam. */
  async reset_settings() {
    await writeJson(SETTINGS_FILE, DEFAULT_SETTINGS);
    return DEFAULT_SETTINGS;
  },

  async get_settings() {
    return readSettings();
  },

  /** Uso de disco por pasta da pasta de dados do launcher (instâncias, bibliotecas, ativos e outros). */
  async open_data_folder() {
    await fs.mkdir(DATA_DIR, { recursive: true });
    openFolder(DATA_DIR);
    return null;
  },

  async storage_usage() {
    const labels: Record<string, string> = {
      instances: "Instâncias (mundos, configs e mods)",
      versions: "Versões do Minecraft",
      libraries: "Bibliotecas",
      assets: "Ativos do Minecraft (sons e texturas)",
      forge: "Instaladores do Forge",
      skins: "Skins das contas piratas",
    };
    const entries = await fs.readdir(DATA_DIR, { withFileTypes: true }).catch(() => []);
    const items: Array<{ name: string; label: string; bytes: number }> = [];
    for (const entry of entries) {
      const full = path.join(DATA_DIR, entry.name);
      const bytes = entry.isDirectory() ? await directorySize(full) : (await fs.stat(full).catch(() => null))?.size ?? 0;
      items.push({ name: entry.name, label: labels[entry.name] ?? entry.name, bytes });
    }
    items.sort((a, b) => b.bytes - a.bytes);
    return { dataDir: DATA_DIR, totalBytes: items.reduce((sum, item) => sum + item.bytes, 0), items };
  },

  async save_settings(params) {
    const next = sanitizeSettings((params.settings ?? {}) as Partial<Settings>);
    await writeJson(SETTINGS_FILE, next);
    return next;
  },

  async list_instances() {
    return readInstances();
  },

  async create_instance(params) {
    const name = requireString(params, "name");
    const minecraftVersion = requireString(params, "minecraftVersion");
    if (!VERSION_RE.test(minecraftVersion)) {
      throw new Error(`Versão inválida: ${minecraftVersion}`);
    }
    const id = `${minecraftVersion.replace(/\./g, "-")}-${Date.now().toString(36)}`;
    const instance: StoredInstance = {
      id,
      name,
      minecraftVersion,
      gameDir: path.join(DATA_DIR, "instances", id),
      jvmArgs: [],
      minMemoryMb: 512,
      maxMemoryMb: (await readSettings()).defaultMemoryMb,
      yinBuild: "yin",
      useYin: typeof params.useYin === "boolean" ? params.useYin : undefined,
      loader: "vanilla",
      playtimeMinutes: 0,
      lastPlayed: null,
    };
    await fs.mkdir(instance.gameDir, { recursive: true });
    await updateInstances((list) => {
      list.push(instance);
    });
    return instance;
  },

  /** Login pela página da Microsoft: devolve o endereço para abrir na janela. */
  async ms_browser_start() {
    msBrowserLogin?.cancel();
    msBrowserLogin = await startBrowserLogin();
    void finishMsLogin(msBrowserLogin.tokens);
    return { url: msBrowserLogin.url };
  },

  /**
   * Inicia o login Microsoft pelo código de dispositivo. Devolve o código para o
   * usuário digitar em microsoft.com/link. Quando o usuário confirma, a conta é salva
   * e o evento `ms-login` avisa a interface (status "ok" ou "error").
   */
  async ms_login_start() {
    const view = (prompt: DeviceCodePrompt) => ({
      userCode: prompt.userCode,
      verificationUri: prompt.verificationUri,
      expiresInSec: Math.max(0, Math.round((prompt.expiresAt - Date.now()) / 1000)),
    });
    if (msLogin) {
      return view(await msLogin);
    }
    msLogin = startDeviceCode();
    const prompt = await msLogin.catch((error: unknown) => {
      msLogin = null;
      throw error;
    });
    void finishMsLogin(pollDeviceToken(prompt)).finally(() => {
      msLogin = null;
    });
    return view(prompt);
  },

  async list_accounts() {
    const offline = (await readAccounts()).map((a) => ({
      kind: "offline" as const,
      username: a.username,
      uuid: a.uuid,
      ownsGame: true,
    }));
    const microsoft = await readMsMeta();
    return [...microsoft, ...offline];
  },

  async add_offline_account(params) {
    const account = createOfflineAccount(requireString(params, "username"));
    return updateAccounts((list) => {
      if (list.some((a) => a.uuid === account.uuid)) {
        throw new Error("Essa conta offline já existe.");
      }
      list.push(account);
      return account;
    });
  },

  async remove_account(params) {
    const uuid = requireString(params, "uuid");
    await updateAccounts((list) => {
      const index = list.findIndex((a) => a.uuid === uuid);
      if (index >= 0) {
        list.splice(index, 1);
      }
    });
    await updateMsAccounts((list) => {
      const index = list.findIndex((a) => a.uuid === uuid);
      if (index >= 0) {
        list.splice(index, 1);
      }
    });
    await removeSkin(DATA_DIR, uuid);
    return null;
  },

  /** Grava a skin (PNG em base64) de uma conta offline. Valida o arquivo antes de salvar. */
  async set_offline_skin(params) {
    const uuid = requireString(params, "uuid");
    const dataBase64 = requireString(params, "dataBase64");
    const data = Buffer.from(dataBase64, "base64");
    const error = validateSkinPng(data);
    if (error) {
      throw new Error(error);
    }
    const account = (await readAccounts()).find((a) => a.uuid === uuid);
    if (!account) {
      throw new Error("Conta offline não encontrada.");
    }
    await writeSkin(DATA_DIR, uuid, data);
    return { dataUrl: `data:image/png;base64,${data.toString("base64")}`, maxBytes: MAX_SKIN_BYTES };
  },

  /** Devolve a skin de uma conta offline como data URL, ou null se não houver skin. */
  async get_offline_skin(params) {
    const uuid = requireString(params, "uuid");
    const data = await readSkin(DATA_DIR, uuid);
    return data ? { dataUrl: `data:image/png;base64,${data.toString("base64")}`, maxBytes: MAX_SKIN_BYTES } : null;
  },

  async remove_offline_skin(params) {
    await removeSkin(DATA_DIR, requireString(params, "uuid"));
    return null;
  },

  async yin_online() {
    try {
      return await loadOnline();
    } catch {
      return null;
    }
  },

  async open_support() {
    openFolder(SUPPORT_URL);
    return null;
  },

  async news() {
    try {
      return { items: await loadNews() };
    } catch (error) {
      return { items: [], error: error instanceof Error ? error.message : "Não foi possível carregar as novidades." };
    }
  },

  async list_servers() {
    return readServers();
  },

  async add_server(params) {
    const name = requireString(params, "name");
    const address = parseServerAddress(requireString(params, "address"));
    return updateServers((list) => {
      const server: StoredServer = { id: `${Date.now().toString(36)}`, name, ...address };
      list.push(server);
      return server;
    });
  },

  /** Ícone e jogadores de um servidor salvo. O ícone fica guardado para quando ele estiver fora do ar. */
  async server_status(params) {
    const id = requireString(params, "id");
    const server = (await readServers()).find((s) => s.id === id);
    if (!server) {
      throw new Error("Servidor não encontrado.");
    }
    const status = await pingServer(server.host, server.port).catch(() => null);
    if (status?.favicon && status.favicon !== server.favicon) {
      await updateServers((list) => {
        const stored = list.find((s) => s.id === id);
        if (stored) {
          stored.favicon = status.favicon!;
        }
      });
    }
    return {
      reachable: status !== null,
      favicon: status?.favicon ?? server.favicon ?? null,
      online: status?.online ?? 0,
      max: status?.max ?? 0,
    };
  },

  async remove_server(params) {
    const id = requireString(params, "id");
    await updateServers((list) => {
      const index = list.findIndex((s) => s.id === id);
      if (index >= 0) {
        list.splice(index, 1);
      }
    });
    return null;
  },

  /** Troca o nick de uma conta offline. O UUID muda junto, porque é derivado do nick. */
  async rename_offline_account(params) {
    const uuid = requireString(params, "uuid");
    const username = requireString(params, "username");
    const error = validateOfflineUsername(username);
    if (error) {
      throw new Error(error);
    }
    const renamed = createOfflineAccount(username);
    return updateAccounts((list) => {
      const index = list.findIndex((a) => a.uuid === uuid);
      if (index < 0) {
        throw new Error("Conta offline não encontrada.");
      }
      if (list.some((a, i) => i !== index && a.uuid === renamed.uuid)) {
        throw new Error("Já existe uma conta offline com esse nick.");
      }
      list[index] = renamed;
      return { kind: "offline" as const, username: renamed.username, uuid: renamed.uuid, ownsGame: true };
    }).then(async (result) => {
      await moveSkin(DATA_DIR, uuid, result.uuid);
      return result;
    });
  },

  /** Versões de um loader para um Minecraft, para a escolha na interface. */
  async list_loader_versions(params) {
    const loader = requireString(params, "loader");
    if (!isLoaderId(loader)) {
      throw new Error("Loader desconhecido.");
    }
    return listLoaderVersions(loader, requireString(params, "minecraftVersion"));
  },

  /** Instala o Fabric. Sem versão escolhida, usa a estável mais recente. */
  async install_fabric(params) {
    const instance = await findInstance(requireString(params, "instanceId"));
    const loaderVersion = optionalString(params, "version") ?? (await fetchLatestFabricLoader(instance.minecraftVersion));
    if (!loaderVersion) {
      throw new Error(`O Fabric não tem suporte para o Minecraft ${instance.minecraftVersion}.`);
    }
    await loadFabricProfile(DATA_DIR, instance.minecraftVersion, loaderVersion);
    return updateInstances((list) => {
      const stored = findStored(list, instance.id);
      setLoader(stored, "fabric", { fabricLoaderVersion: loaderVersion });
      return stored;
    });
  },

  /** Instala o Forge. Sem versão escolhida, usa a recomendada para o Minecraft. */
  async install_forge(params) {
    const instance = await findInstance(requireString(params, "instanceId"));
    const forgeVersion = optionalString(params, "version") ?? (await fetchRecommendedForge(instance.minecraftVersion));
    if (!forgeVersion) {
      throw new Error(`O Forge não tem versão para o Minecraft ${instance.minecraftVersion}.`);
    }
    const { settings, log, javaPath } = await installContext(instance);
    const forgeVersionId = await installForge({
      dataDir: DATA_DIR,
      javaPath,
      minecraftVersion: instance.minecraftVersion,
      forgeVersion,
      retries: settings.retries,
      timeoutMs: settings.networkTimeoutSec * 1000,
      log,
    });
    return updateInstances((list) => {
      const stored = findStored(list, instance.id);
      setLoader(stored, "forge", { forgeVersionId });
      return stored;
    });
  },

  /** Instala o NeoForge (1.20.2 em diante). Sem versão escolhida, usa a mais recente estável. */
  async install_neoforge(params) {
    const instance = await findInstance(requireString(params, "instanceId"));
    const neoForgeVersion = optionalString(params, "version") ?? (await listLoaderVersions("neoforge", instance.minecraftVersion)).recommended;
    if (!neoForgeVersion) {
      throw new Error(`O NeoForge não tem versão para o Minecraft ${instance.minecraftVersion}.`);
    }
    const { settings, log, javaPath } = await installContext(instance);
    const neoforgeVersionId = await installNeoForge({
      dataDir: DATA_DIR,
      javaPath,
      neoForgeVersion,
      retries: settings.retries,
      timeoutMs: settings.networkTimeoutSec * 1000,
      log,
    });
    return updateInstances((list) => {
      const stored = findStored(list, instance.id);
      setLoader(stored, "neoforge", { neoforgeVersionId });
      return stored;
    });
  },

  /** Instala o Quilt. Sem versão escolhida, usa a mais recente estável. */
  async install_quilt(params) {
    const instance = await findInstance(requireString(params, "instanceId"));
    const quiltVersion = optionalString(params, "version") ?? (await listLoaderVersions("quilt", instance.minecraftVersion)).recommended;
    if (!quiltVersion) {
      throw new Error(`O Quilt não tem versão para o Minecraft ${instance.minecraftVersion}.`);
    }
    await loadQuiltProfile(DATA_DIR, instance.minecraftVersion, quiltVersion);
    return updateInstances((list) => {
      const stored = findStored(list, instance.id);
      setLoader(stored, "quilt", { quiltLoaderVersion: quiltVersion });
      return stored;
    });
  },

  /** Busca no Modrinth com filtros e paginação. Por padrão filtra pela versão e pelo loader da instância. */
  async mods_search(params) {
    const { instance, loader } = await requireModdedInstance(requireString(params, "instanceId"));
    const query = typeof params.query === "string" ? params.query.trim().slice(0, 100) : "";
    const gameVersion = params.gameVersion === undefined ? instance.minecraftVersion : (optionalString(params, "gameVersion") ?? "");
    const modLoader = params.loader === undefined ? loader : (optionalString(params, "loader") ?? "");
    const category = optionalString(params, "category");
    const sort = SORTS.includes(params.sort as string) ? (params.sort as ModSort) : "relevance";
    const pageSize = 20;
    const page = Math.max(1, Math.floor(Number(params.page) || 1));
    const result = await searchMods(query, {
      gameVersion: gameVersion || undefined,
      loader: modLoader || undefined,
      category,
      sort,
      offset: (page - 1) * pageSize,
      limit: pageSize,
    });
    return { ...result, page, pageSize };
  },

  /** Versões de um mod compatíveis com a instância, para escolher qual instalar. */
  async mods_versions(params) {
    const { instance, loader } = await requireModdedInstance(requireString(params, "instanceId"));
    return listModVersions(requireString(params, "projectId"), instance.minecraftVersion, loader);
  },

  async mods_installed(params) {
    const instance = (await readInstances()).find((i) => i.id === requireString(params, "instanceId"));
    if (!instance) {
      throw new Error("Instância não encontrada.");
    }
    return readInstalledMods(instance.gameDir);
  },

  /** Instala o mod e as dependências obrigatórias dele (ex.: Fabric API). */
  async mods_install(params) {
    const { instance, loader } = await requireModdedInstance(requireString(params, "instanceId"));
    const projectId = requireString(params, "projectId");
    const chosenVersion = optionalString(params, "versionId");
    const settings = await readSettings();
    return lockedMods(async () => {
      const installed = await readInstalledMods(instance.gameDir);
      if (installed.some((m) => m.projectId === projectId)) {
        throw new Error("Este mod já está instalado.");
      }
      // Arquivos baixados nesta instalação: se algo falhar no meio, saem da pasta em vez de ficarem órfãos.
      const downloaded: string[] = [];
      const add = async (id: string, dependency: boolean, depth: number): Promise<void> => {
        if (depth > 3 || installed.some((m) => m.projectId === id)) {
          return;
        }
        const version = id === projectId && chosenVersion
          ? await fetchModVersion(chosenVersion)
          : await findModVersion(id, instance.minecraftVersion, loader);
        if (version && version.projectId !== id) {
          throw new Error("A versão escolhida não é deste mod.");
        }
        const file = version ? pickModFile(version) : null;
        if (!version || !file) {
          throw new Error(`Não há versão de ${id} para o Minecraft ${instance.minecraftVersion} com ${loader === "fabric" ? "Fabric" : "Forge"}.`);
        }
        const same = await findSameModFile(instance.gameDir, file.fileName);
        if (same) {
          // Dependência que já está na pasta (ex.: Fabric API do Yin, Sodium dos mods de desempenho): usa a que existe.
          if (dependency) return;
          throw new Error(`Este mod já está na pasta mods (${same}). Remova o arquivo antigo antes de instalar outra versão.`);
        }
        await downloadModFile(instance.gameDir, file, settings.retries, settings.networkTimeoutSec * 1000);
        downloaded.push(file.fileName);
        const info = await fetchProjectInfo(id);
        const record: InstalledMod = {
          projectId: id,
          title: info.title,
          versionNumber: version.versionNumber,
          fileName: file.fileName,
          dependency,
          iconUrl: info.iconUrl,
          enabled: true,
        };
        installed.push(record);
        for (const dep of version.dependencies) {
          if (dep.dependencyType === "required" && dep.projectId) {
            await add(dep.projectId, true, depth + 1);
          }
        }
      };
      try {
        await add(projectId, false, 0);
      } catch (error) {
        await Promise.all(downloaded.map((name) => removeModFile(instance.gameDir, name)));
        throw error;
      }
      await writeInstalledMods(instance.gameDir, installed);
      return installed;
    });
  },

  /** Ativa ou desativa um mod sem apagar o jar. Desativado não entra no jogo. */
  async mods_set_enabled(params) {
    const instance = (await readInstances()).find((i) => i.id === requireString(params, "instanceId"));
    if (!instance) {
      throw new Error("Instância não encontrada.");
    }
    const projectId = requireString(params, "projectId");
    const enabled = params.enabled === true;
    return lockedMods(async () => {
      const installed = await readInstalledMods(instance.gameDir);
      const target = installed.find((m) => m.projectId === projectId);
      if (!target) {
        throw new Error("Mod não encontrado nesta instância.");
      }
      await setModFileEnabled(instance.gameDir, target, enabled);
      target.enabled = enabled;
      await writeInstalledMods(instance.gameDir, installed);
      return installed;
    });
  },

  /** Remove só o mod pedido. Dependências ficam, porque outros mods podem usá-las. */
  async mods_remove(params) {
    const instance = (await readInstances()).find((i) => i.id === requireString(params, "instanceId"));
    if (!instance) {
      throw new Error("Instância não encontrada.");
    }
    const projectId = requireString(params, "projectId");
    return lockedMods(async () => {
      const installed = await readInstalledMods(instance.gameDir);
      const target = installed.find((m) => m.projectId === projectId);
      if (!target) {
        return installed;
      }
      await removeModFile(instance.gameDir, target.fileName);
      const rest = installed.filter((m) => m.projectId !== projectId);
      await writeInstalledMods(instance.gameDir, rest);
      return rest;
    });
  },

  async releases() {
    try {
      return { items: await loadReleases() };
    } catch (error) {
      return { items: [], error: error instanceof Error ? error.message : "Não foi possível carregar as versões." };
    }
  },

  /** Nome, memória e argumentos de uma instância. */
  async update_instance(params) {
    const instanceId = requireString(params, "instanceId");
    return updateInstances((list) => {
      const stored = findStored(list, instanceId);
      const name = optionalString(params, "name");
      if (name) stored.name = name.slice(0, 40);
      if (typeof params.useYin === "boolean") stored.useYin = params.useYin;
      if (params.maxMemoryMb !== undefined) {
        stored.maxMemoryMb = clampInt(params.maxMemoryMb, 512, 32768, stored.maxMemoryMb);
        stored.minMemoryMb = Math.min(stored.minMemoryMb, stored.maxMemoryMb);
      }
      if (typeof params.jvmArgs === "string") {
        stored.jvmArgs = params.jvmArgs.slice(0, 500).split(/\s+/).filter(Boolean);
      }
      return stored;
    });
  },

  /** Apaga a instância e a pasta dela, com mundos e mods. A interface confirma antes. */
  async delete_instance(params) {
    const instance = await findInstance(requireString(params, "instanceId"));
    requireClosed(instance.id);
    // Só apaga o que está dentro da pasta de instâncias do launcher.
    const root = path.resolve(DATA_DIR, "instances");
    const folder = path.resolve(instance.gameDir);
    if (path.dirname(folder) === root) {
      await fs.rm(folder, { recursive: true, force: true });
    }
    await updateInstances((list) => {
      const index = list.findIndex((i) => i.id === instance.id);
      if (index >= 0) list.splice(index, 1);
    });
    return null;
  },

  async open_instance_folder(params) {
    const instance = await findInstance(requireString(params, "instanceId"));
    const sub = optionalString(params, "sub") ?? "";
    if (!["", "mods", "saves", "screenshots", "resourcepacks"].includes(sub)) {
      throw new Error("Pasta desconhecida.");
    }
    const folder = path.join(instance.gameDir, sub);
    await fs.mkdir(folder, { recursive: true });
    openFolder(folder);
    return null;
  },

  /** A skin da conta: o arquivo guardado (pirata) ou a da Mojang (original). */
  async account_skin(params) {
    const uuid = requireString(params, "uuid");
    if ((await readMsMeta()).some((a) => a.uuid === uuid)) {
      return (await fetchMojangSkin(uuid).catch(() => null)) ?? defaultSkin(DATA_DIR, uuid);
    }
    const data = await readSkin(DATA_DIR, uuid).catch(() => null);
    return data ? { dataUrl: `data:image/png;base64,${data.toString("base64")}` } : defaultSkin(DATA_DIR, uuid);
  },

  async get_cosmetics(params) {
    const instance = await findInstance(requireString(params, "instanceId"));
    return readCosmetics(instance.gameDir, instance.minecraftVersion);
  },

  async save_cosmetics(params) {
    const instance = await findInstance(requireString(params, "instanceId"));
    requireClosed(instance.id);
    const settings = (params.settings ?? {}) as Record<string, unknown>;
    await writeCosmetics(instance.gameDir, instance.minecraftVersion, params.enabled === true, settings);
    return null;
  },

  /** Duplica uma instância: copia configs, opções e mods (sem mundos). O loader e a versão vêm junto. */
  async clone_instance(params) {
    const sourceId = requireString(params, "sourceId");
    const name = requireString(params, "name");
    const source = (await readInstances()).find((i) => i.id === sourceId);
    if (!source) {
      throw new Error("Instância de origem não encontrada.");
    }
    const id = `${source.minecraftVersion.replace(/\./g, "-")}-${Date.now().toString(36)}`;
    const copy: StoredInstance = {
      ...source,
      id,
      name,
      gameDir: path.join(DATA_DIR, "instances", id),
      playtimeMinutes: 0,
      lastPlayed: null,
    };
    await fs.mkdir(copy.gameDir, { recursive: true });
    const sourceExists = await fs.access(source.gameDir).then(() => true, () => false);
    if (sourceExists) {
      await fs.cp(source.gameDir, copy.gameDir, {
        recursive: true,
        filter: (from) => {
          const top = path.relative(source.gameDir, from).split(path.sep)[0] ?? "";
          return !CLONE_SKIP.has(top);
        },
      });
    }
    await updateInstances((list) => {
      list.push(copy);
    });
    return copy;
  },

  async running_instances() {
    return [...running, ...starting];
  },

  async play(params) {
    const instanceId = requireString(params, "instanceId");
    if (running.has(instanceId)) {
      throw new Error("Esta instância já está aberta. Feche o Minecraft dela antes de jogar de novo.");
    }
    if (starting.has(instanceId)) {
      throw new Error("Esta instância já está abrindo. Aguarde a janela do jogo.");
    }
    starting.add(instanceId);
    try {
      return await startGame(params, instanceId);
    } finally {
      starting.delete(instanceId);
    }
  },
};

/** Pedidos em andamento. Ao fechar a entrada, o processo espera eles terminarem antes de sair. */
let active = 0;
let inputClosed = false;
function maybeExit(): void {
  if (inputClosed && active === 0) {
    process.exit(0);
  }
}

const rl = createInterface({ input: process.stdin });
// Um erro solto em um download ou evento não pode derrubar o launcher inteiro: fica registrado e segue.
function recordCrash(error: unknown): void {
  const text = error instanceof Error ? error.stack ?? error.message : String(error);
  process.stderr.write(`erro não tratado: ${text}\n`);
  send({ event: "log", data: { source: "launcher", text: `Erro interno: ${text.split(/\r?\n/)[0]}`, at: Date.now() } });
}
process.on("uncaughtException", recordCrash);
process.on("unhandledRejection", recordCrash);

rl.on("line", (line) => {
  let request: { id?: number; method?: string; params?: Record<string, unknown> };
  try {
    request = JSON.parse(line) as typeof request;
  } catch {
    return;
  }
  const { id, method } = request;
  const handler = method ? methods[method] : undefined;
  active++;
  void (async () => {
    try {
      if (!handler) {
        throw new Error(`Método desconhecido: ${String(method)}`);
      }
      send({ id, result: await handler(request.params ?? {}) });
    } catch (error) {
      send({ id, error: error instanceof Error ? error.message : "Erro inesperado." });
    } finally {
      active--;
      maybeExit();
    }
  })();
});
rl.on("close", () => {
  inputClosed = true;
  maybeExit();
});

send({ event: "ready", data: { dataDir: DATA_DIR } });
