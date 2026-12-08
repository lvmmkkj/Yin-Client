import path from "node:path";
import { installYinBuild } from "./yinBuild.js";
import { YinClientConnector } from "./yinClient.js";
import { refreshMicrosoftAccount } from "./microsoftAuth.js";
import { loadFabricProfile } from "./fabric.js";
import { loadForgeProfile } from "./forge.js";
import { loadNeoForgeProfile, loadQuiltProfile } from "./loaders.js";
import { pickJava, detectJava, requiredJavaMajor, installJava } from "./java.js";
import { buildArgs, prepareNatives, runGame, type GameWindow, type RunHandle } from "./launch.js";
import { downloadGameFiles, fetchVersionJson, fetchVersionManifest, findVersion, resolveVersion } from "./versions.js";
import type { Account, InstanceConfig, LogLine, ProgressEvent, VersionJson, VersionManifest } from "./types.js";
import { promises as fs } from "node:fs";

export interface SessionOptions {
  /** Pasta base do launcher: contém versions/, libraries/, assets/, runtimes/, instances/. */
  dataDir: string;
  account: Account;
  instance: InstanceConfig;
  yin: YinClientConnector;
  /** Se true, o Yin-Client é instalado nas mods/ da instância quando houver build compatível. */
  installYin: boolean;
  /** Ajustes de rede (settings do launcher). */
  downloads?: { concurrency: number; retries: number; timeoutMs: number };
  /** Argumentos JVM padrão do launcher, colocados antes dos da instância. */
  defaultJvmArgs?: string[];
  /** Servidor favorito para entrar direto ao abrir o jogo. */
  server?: { host: string; port: number };
  window?: GameWindow;
  onProgress?: (event: ProgressEvent) => void;
  onLog?: (line: LogLine) => void;
}

export interface SessionResult {
  handle: RunHandle;
  account: Account;
  notes: string[];
}

/**
 * Fluxo completo de "Jogar": renova a conta, resolve a versão, baixa o que falta,
 * prepara natives, instala o Yin-Client, escolhe o Java e inicia o processo.
 * Erros de etapa lançam exceção com mensagem em português.
 */
export async function playInstance(options: SessionOptions): Promise<SessionResult> {
  const { dataDir, instance } = options;
  const log = (text: string): void => options.onLog?.({ source: "launcher", text, at: Date.now() });
  const notes: string[] = [];

  let account = options.account;
  if (account.kind === "microsoft") {
    account = await refreshMicrosoftAccount(account);
    if (!account.ownsGame) {
      throw new Error("Esta conta Microsoft não possui o Minecraft Java Edition.");
    }
  }

  const manifest = await fetchVersionManifest();
  const entry = findVersion(manifest, instance.minecraftVersion);
  if (!entry) {
    throw new Error(`A versão ${instance.minecraftVersion} não existe no manifesto oficial.`);
  }
  const versionJson = instance.fabricLoaderVersion
    ? await loadFabricProfile(dataDir, instance.minecraftVersion, instance.fabricLoaderVersion)
    : instance.quiltLoaderVersion
      ? await loadQuiltProfile(dataDir, instance.minecraftVersion, instance.quiltLoaderVersion)
    : instance.neoforgeVersionId
      ? await loadNeoForgeProfile(dataDir, instance.neoforgeVersionId)
    : instance.forgeVersionId
      ? await loadForgeProfile(dataDir, instance.forgeVersionId)
      : await fetchVersionJson(entry, dataDir);
  const json = await resolveVersion(versionJson, (id) => loadParentVersion(dataDir, id, manifest));

  const files = await downloadGameFiles(json, {
    cacheDir: dataDir,
    onProgress: options.onProgress,
    concurrency: options.downloads?.concurrency,
    retries: options.downloads?.retries,
    timeoutMs: options.downloads?.timeoutMs,
  });

  const nativesDir = path.join(dataDir, "versions", json.id, "natives");
  await prepareNatives(path.join(dataDir, "libraries"), files.libraries, nativesDir);

  if (options.installYin && instance.yinBuild) {
    const status = await options.yin.loadManifest();
    if (status.kind === "unavailable") {
      notes.push(`Yin-Client indisponível: ${status.reason} O jogo abriu sem o client.`);
    } else {
      const build = status.manifest.minecraft[instance.minecraftVersion];
      if (!build) {
        notes.push(`O Yin-Client ainda não tem build para ${instance.minecraftVersion}.`);
      } else {
        await installYinBuild(instance.gameDir, build, options.yin, status.manifest, { onProgress: options.onProgress, retries: options.downloads?.retries, timeoutMs: options.downloads?.timeoutMs });
        notes.push(status.kind === "fallback" ? `Yin-Client: ${status.reason}` : `Yin-Client ${status.manifest.version} instalado.`);
      }
    }
  }

  const javaPath = await resolveJava(instance, json, dataDir, log);
  await fs.mkdir(instance.gameDir, { recursive: true });
  const args = buildArgs({
    config: { ...instance, jvmArgs: [...(options.defaultJvmArgs ?? []), ...instance.jvmArgs] },
    json,
    clientJar: files.clientJar,
    libraries: files.libraries,
    libRoot: path.join(dataDir, "libraries"),
    assetsDir: files.assetsDir,
    account,
    javaPath,
    nativesDir,
    server: options.server,
    window: options.window,
  });
  const secrets = account.kind === "microsoft" ? [account.accessToken] : [];
  const handle = runGame({ javaPath, args, workingDir: instance.gameDir, nativesDir }, secrets, (line) => options.onLog?.(line));
  return { handle, account, notes };
}

async function resolveJava(instance: InstanceConfig, json: VersionJson, dataDir: string, log: (t: string) => void): Promise<string> {
  if (instance.javaPath) {
    return instance.javaPath;
  }
  const major = json.javaVersion?.majorVersion ?? requiredJavaMajor(instance.minecraftVersion);
  return findJavaForMajor(instance, major, dataDir, log);
}

/** Java instalado que serve para a versão pedida, ou baixa o Temurin se não houver. */
export async function findJavaForMajor(
  instance: Pick<InstanceConfig, "minecraftVersion">,
  major: number,
  dataDir: string,
  log: (t: string) => void,
): Promise<string> {
  const runtimes = await detectJava();
  const match = pickJava(runtimes, major);
  if (match) {
    return match.path;
  }
  log(`Java ${major} não encontrado. Baixando o Temurin ${major}…`);
  try {
    const installed = await installJava(major, dataDir);
    log(`Java ${major} instalado em ${installed}`);
    return installed;
  } catch (error) {
    throw new Error(`Java ${major} é necessário para ${instance.minecraftVersion}. ${error instanceof Error ? error.message : ""}`);
  }
}

async function loadParentVersion(dataDir: string, id: string, manifest: VersionManifest): Promise<VersionJson> {
  const entry = findVersion(manifest, id);
  if (!entry) {
    throw new Error(`Versão pai ${id} não encontrada no manifesto oficial.`);
  }
  return fetchVersionJson(entry, dataDir);
}
