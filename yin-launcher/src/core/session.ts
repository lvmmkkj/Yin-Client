import os from "node:os";
import path from "node:path";
import { installYinBuild, removeYinBuild } from "./yinBuild.js";
import { syncPerformanceMods } from "./performanceMods.js";
import { YIN_EDITIONS, YIN_FABRIC_LOADER, YIN_FORGE_ID, YIN_FORGE_VERSION, type YinEdition } from "./yinEditions.js";
import { YinClientConnector } from "./yinClient.js";
import { refreshMicrosoftAccount } from "./microsoftAuth.js";
import { loadFabricProfile } from "./fabric.js";
import { installForge, loadForgeProfile } from "./forge.js";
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
  /** Se true, o client foi desligado nesta instância e o jar dele sai de mods/. */
  removeYin?: boolean;
  /** Sodium e companhia junto do client nas versões novas. */
  performanceMods?: boolean;
  /** Ajustes de rede (settings do launcher). */
  downloads?: { concurrency: number; retries: number; timeoutMs: number };
  /** Argumentos JVM padrão do launcher, colocados antes dos da instância. */
  defaultJvmArgs?: string[];
  /** Servidor favorito para entrar direto ao abrir o jogo. */
  server?: { host: string; port: number };
  window?: GameWindow;
  /** Opções do modo avançado do launcher. */
  advanced?: { javaPath: string; minMemoryMb: number; priority: "normal" | "above" | "high"; gameArgs: string[] };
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
  // O client só entra onde ele roda: sem loader (o launcher põe um por baixo) ou com o loader certo.
  const edition = YIN_EDITIONS[instance.minecraftVersion];
  const own = instance.fabricLoaderVersion ? "fabric"
    : instance.forgeVersionId ? "forge"
    : instance.neoforgeVersionId ? "neoforge"
    : instance.quiltLoaderVersion ? "quilt"
    : "vanilla";
  const withYin = options.installYin && edition !== undefined && (own === "vanilla" || own === edition.loader);
  const underneath = withYin && own === "vanilla" ? edition : undefined;

  const versionJson = underneath
    ? await loadUnderneath(options, underneath, log)
    : instance.fabricLoaderVersion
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

  if (withYin) {
    const status = await options.yin.loadManifest();
    const build = status.kind === "unavailable" ? undefined : status.manifest.minecraft[instance.minecraftVersion];
    if (status.kind === "unavailable") {
      notes.push(`Yin-Client não foi atualizado: ${status.reason}`);
    } else if (!build) {
      notes.push(`A última versão do Yin-Client não traz o ${instance.minecraftVersion}.`);
    } else {
      await installYinBuild(instance.gameDir, build, { onProgress: options.onProgress, retries: options.downloads?.retries, timeoutMs: options.downloads?.timeoutMs });
      notes.push(`Yin-Client ${status.manifest.version} instalado.`);
    }
  } else if (options.installYin) {
    await removeYinBuild(instance.gameDir);
    notes.push(edition
      ? `O Yin-Client na ${instance.minecraftVersion} precisa de Vanilla ou ${edition.loader === "forge" ? "Forge" : "Fabric"}. O jogo abriu sem o client.`
      : `O Yin-Client não existe para a ${instance.minecraftVersion}. O jogo abriu sem o client.`);
  } else if (options.removeYin) {
    await removeYinBuild(instance.gameDir);
  }

  if (withYin && edition.loader === "fabric") {
    try {
      const added = await syncPerformanceMods(instance.gameDir, instance.minecraftVersion, options.performanceMods !== false, {
        onProgress: options.onProgress,
        retries: options.downloads?.retries,
        timeoutMs: options.downloads?.timeoutMs,
      });
      if (added.length) notes.push(`Mods de desempenho instalados: ${added.join(", ")}.`);
    } catch (error) {
      // Sem eles o jogo abre do mesmo jeito.
      notes.push(`Os mods de desempenho não foram baixados: ${error instanceof Error ? error.message : error}`);
    }
  }

  // O Java escolhido na instância vale mais que o do modo avançado.
  const custom = instance.javaPath ? "" : options.advanced?.javaPath ?? "";
  if (custom && !(await fs.stat(custom).then((s) => s.isFile(), () => false))) {
    throw new Error("O Java definido no Modo Avançado não existe. Corrija o caminho ou restaure os padrões.");
  }
  const javaPath = custom || (await resolveJava(instance, json, dataDir, log));
  const minimum = options.advanced?.minMemoryMb ?? 0;
  await fs.mkdir(instance.gameDir, { recursive: true });
  if (files.legacyAssets?.mapToResources) {
    await fs.cp(files.legacyAssets.dir, path.join(instance.gameDir, "resources"), { recursive: true, force: false });
  }
  const args = buildArgs({
    config: {
      ...instance,
      jvmArgs: [...(options.defaultJvmArgs ?? []), ...instance.jvmArgs],
      minMemoryMb: minimum ? Math.min(minimum, instance.maxMemoryMb) : instance.minMemoryMb,
    },
    json,
    clientJar: files.clientJar,
    libraries: files.libraries,
    libRoot: path.join(dataDir, "libraries"),
    assetsDir: files.assetsDir,
    gameAssetsDir: files.legacyAssets?.dir,
    account,
    javaPath,
    nativesDir,
    server: options.server,
    window: options.window,
    extraGameArgs: options.advanced?.gameArgs,
  });
  const secrets = account.kind === "microsoft" ? [account.accessToken] : [];
  const handle = runGame({ javaPath, args, workingDir: instance.gameDir, nativesDir }, secrets, (line) => options.onLog?.(line));
  const priority = options.advanced?.priority;
  if (handle.pid && priority && priority !== "normal") {
    try {
      os.setPriority(handle.pid, priority === "high" ? os.constants.priority.PRIORITY_HIGH : os.constants.priority.PRIORITY_ABOVE_NORMAL);
    } catch {
      notes.push("O sistema não deixou mudar a prioridade do jogo.");
    }
  }
  return { handle, account, notes };
}

/** Forge ou Fabric usado só para carregar o client numa instância Vanilla. */
async function loadUnderneath(options: SessionOptions, edition: YinEdition, log: (t: string) => void): Promise<VersionJson> {
  const { dataDir, instance } = options;
  if (edition.loader === "fabric") {
    return loadFabricProfile(dataDir, instance.minecraftVersion, YIN_FABRIC_LOADER);
  }
  try {
    return await loadForgeProfile(dataDir, YIN_FORGE_ID);
  } catch {
    log("Preparando o Forge que carrega o Yin-Client…");
    const id = await installForge({
      dataDir,
      javaPath: await findJavaForMajor(instance, 8, dataDir, log),
      minecraftVersion: instance.minecraftVersion,
      forgeVersion: YIN_FORGE_VERSION,
      retries: options.downloads?.retries ?? 3,
      timeoutMs: options.downloads?.timeoutMs ?? 30_000,
      log,
    });
    return loadForgeProfile(dataDir, id);
  }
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
