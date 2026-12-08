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
import { promises as fs } from "node:fs";
import os from "node:os";
import path from "node:path";
import { YinClientConnector } from "../core/yinClient.js";
import { createOfflineAccount } from "../core/offline.js";
import { protectSecret, unprotectSecret } from "../core/secrets.js";
import { playInstance } from "../core/session.js";
import { POPULAR_VERSIONS } from "../core/versions.js";
import {
  AUTH_MESSAGES,
  AuthError,
  completeMinecraftLogin,
  pollDeviceToken,
  startDeviceCode,
} from "../core/microsoftAuth.js";
import type { Account, InstanceConfig, LogLine, MicrosoftAccount, OfflineAccount, ProgressEvent } from "../core/types.js";

/** Instância como o launcher guarda em disco (inclui os campos de exibição). */
interface StoredInstance extends InstanceConfig {
  loader: "vanilla" | "forge" | "fabric";
  playtimeMinutes: number;
  lastPlayed: number | null;
}

const DATA_DIR = process.env.YIN_DATA_DIR ?? path.join(process.env.APPDATA ?? os.homedir(), "YinLauncher");
const INSTANCES_FILE = path.join(DATA_DIR, "instances.json");
const ACCOUNTS_FILE = path.join(DATA_DIR, "accounts.json");
const SETTINGS_FILE = path.join(DATA_DIR, "settings.json");
const VERSION_RE = /^\d+\.\d+(\.\d+)?$/;

/** Ajustes globais do launcher. Valores fora da faixa são limitados ao salvar. */
interface Settings {
  downloadConcurrency: number;
  networkTimeoutSec: number;
  retries: number;
  defaultJvmArgs: string;
  accent: "mono" | "ember" | "jade";
}

const DEFAULT_SETTINGS: Settings = {
  downloadConcurrency: 8,
  networkTimeoutSec: 30,
  retries: 3,
  defaultJvmArgs: "",
  accent: "mono",
};

function clampInt(value: unknown, min: number, max: number, fallback: number): number {
  const n = typeof value === "number" && Number.isFinite(value) ? Math.round(value) : fallback;
  return Math.min(max, Math.max(min, n));
}

function sanitizeSettings(raw: Partial<Settings>): Settings {
  return {
    downloadConcurrency: clampInt(raw.downloadConcurrency, 1, 32, DEFAULT_SETTINGS.downloadConcurrency),
    networkTimeoutSec: clampInt(raw.networkTimeoutSec, 5, 120, DEFAULT_SETTINGS.networkTimeoutSec),
    retries: clampInt(raw.retries, 0, 10, DEFAULT_SETTINGS.retries),
    defaultJvmArgs: typeof raw.defaultJvmArgs === "string" ? raw.defaultJvmArgs.slice(0, 500) : "",
    accent: raw.accent === "ember" || raw.accent === "jade" ? raw.accent : "mono",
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

let msLoginRunning = false;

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

const methods: Record<string, (params: Record<string, unknown>) => Promise<unknown>> = {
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
    return [...POPULAR_VERSIONS];
  },

  async get_settings() {
    return readSettings();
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
      maxMemoryMb: 2048,
      yinBuild: "yin",
      loader: minecraftVersion === "1.8.9" ? "forge" : "vanilla",
      playtimeMinutes: 0,
      lastPlayed: null,
    };
    await fs.mkdir(instance.gameDir, { recursive: true });
    await updateInstances((list) => {
      list.push(instance);
    });
    return instance;
  },

  /**
   * Inicia o login Microsoft pelo código de dispositivo. Devolve o código para o
   * usuário digitar em microsoft.com/link. Quando o usuário confirma, a conta é salva
   * e o evento `ms-login` avisa a interface (status "ok" ou "error").
   */
  async ms_login_start() {
    if (msLoginRunning) {
      throw new Error("Já há um login Microsoft em andamento. Conclua ou aguarde o código expirar.");
    }
    const prompt = await startDeviceCode();
    msLoginRunning = true;
    void (async () => {
      try {
        const tokens = await pollDeviceToken(prompt);
        const account = await completeMinecraftLogin(tokens.access_token, tokens.refresh_token);
        await updateMsAccounts((list) => {
          const index = list.findIndex((a) => a.uuid === account.uuid);
          if (index >= 0) {
            list[index] = account;
          } else {
            list.push(account);
          }
        });
        send({
          event: "ms-login",
          data: { status: "ok", username: account.username, ownsGame: account.ownsGame },
        });
      } catch (error) {
        const message = error instanceof AuthError || error instanceof Error ? error.message : AUTH_MESSAGES.UNKNOWN;
        send({ event: "ms-login", data: { status: "error", message } });
      } finally {
        msLoginRunning = false;
      }
    })();
    return {
      userCode: prompt.userCode,
      verificationUri: prompt.verificationUri,
      expiresInSec: Math.max(0, Math.round((prompt.expiresAt - Date.now()) / 1000)),
    };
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
    return null;
  },

  async play(params) {
    const instanceId = requireString(params, "instanceId");
    const accountUuid = requireString(params, "accountUuid");
    const instance = (await readInstances()).find((i) => i.id === instanceId);
    if (!instance) {
      throw new Error("Instância não encontrada.");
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
      installYin: true,
      downloads: {
        concurrency: settings.downloadConcurrency,
        retries: settings.retries,
        timeoutMs: settings.networkTimeoutSec * 1000,
      },
      defaultJvmArgs: settings.defaultJvmArgs.split(/\s+/).filter(Boolean),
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

    session.handle.exited.then(async (code) => {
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
