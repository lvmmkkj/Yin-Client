/**
 * Loaders de mods: lista as versões disponíveis para um Minecraft e instala a escolhida.
 * Fabric e Quilt usam a API de metadados; Forge e NeoForge leem o maven-metadata.xml e
 * rodam o instalador oficial em modo --installClient.
 */
import path from "node:path";
import { promises as fs } from "node:fs";
import { Downloader } from "./downloader.js";
import { fetchRecommendedForge, runInstaller } from "./forge.js";
import type { VersionJson } from "./types.js";

export type LoaderId = "fabric" | "forge" | "neoforge" | "quilt";

export interface LoaderVersions {
  /** Versões do loader para o Minecraft pedido, da mais nova para a mais antiga. */
  versions: string[];
  /** Versão que o launcher sugere por padrão (recomendada, estável ou a mais nova). */
  recommended: string | null;
}

const USER_AGENT = "YinLauncher/0.1.0";
const FABRIC_META = "https://meta.fabricmc.net/v2";
const QUILT_META = "https://meta.quiltmc.org/v3";
const NEOFORGE_MAVEN = "https://maven.neoforged.net/releases/net/neoforged/neoforge";
const FORGE_MAVEN = "https://maven.minecraftforge.net/net/minecraftforge/forge";

/** Erro de HTTP com o status, para tratar "versão sem suporte" (400/404) diferente de queda de rede. */
class LoaderHttpError extends Error {
  constructor(readonly status: number) {
    super(`Servidor de loaders respondeu ${status}.`);
  }
}

async function getJson<T>(url: string, fetcher: typeof fetch): Promise<T> {
  const response = await fetcher(url, { headers: { "User-Agent": USER_AGENT, Accept: "application/json" } });
  if (!response.ok) {
    throw new LoaderHttpError(response.status);
  }
  return (await response.json()) as T;
}

/** Lista vazia quando o Minecraft não tem a versão no loader (400/404); outros erros continuam. */
async function orEmptyIfUnsupported<T>(task: () => Promise<T>, empty: T): Promise<T> {
  try {
    return await task();
  } catch (error) {
    if (error instanceof LoaderHttpError && (error.status === 400 || error.status === 404)) {
      return empty;
    }
    throw error;
  }
}

/** Prefere a versão estável (sem beta, pre ou rc) quando houver; senão a primeira da lista. */
function pickStable(versions: string[]): string | null {
  return versions.find((v) => !/beta|alpha|pre|rc|snapshot/i.test(v)) ?? versions[0] ?? null;
}

async function getText(url: string, fetcher: typeof fetch): Promise<string> {
  const response = await fetcher(url, { headers: { "User-Agent": USER_AGENT } });
  if (!response.ok) {
    throw new Error(`Servidor de loaders respondeu ${response.status}.`);
  }
  return response.text();
}

/** Versões listadas em um maven-metadata.xml, na ordem em que o maven as publica (antiga primeiro). */
export function parseMavenVersions(xml: string): string[] {
  return [...xml.matchAll(/<version>([^<]+)<\/version>/g)].map((m) => m[1]!.trim());
}

/** Prefixo de versão do NeoForge para um Minecraft: 1.21.1 → "21.1.", 1.20.4 → "20.4.". Null se não há NeoForge. */
export function neoForgePrefix(minecraftVersion: string): string | null {
  const [, major = "0", minor = "0"] = minecraftVersion.split(".");
  const majorN = Number(major);
  const minorN = Number(minor);
  if (majorN < 20 || (majorN === 20 && minorN < 2)) {
    return null;
  }
  return `${majorN}.${minorN}.`;
}

const NONE: LoaderVersions = { versions: [], recommended: null };

export async function listLoaderVersions(loader: LoaderId, minecraftVersion: string, fetcher: typeof fetch = fetch): Promise<LoaderVersions> {
  const mc = encodeURIComponent(minecraftVersion);
  if (loader === "fabric") {
    return orEmptyIfUnsupported(async () => {
      const list = await getJson<Array<{ loader: { version: string; stable: boolean } }>>(`${FABRIC_META}/versions/loader/${mc}`, fetcher);
      const versions = list.map((e) => e.loader.version);
      const stable = list.find((e) => e.loader.stable)?.loader.version ?? versions[0] ?? null;
      return { versions, recommended: stable };
    }, NONE);
  }
  if (loader === "quilt") {
    return orEmptyIfUnsupported(async () => {
      const list = await getJson<Array<{ loader: { version: string } }>>(`${QUILT_META}/versions/loader/${mc}`, fetcher);
      // O meta do Quilt lista da mais antiga para a mais nova; a lista mostrada é da mais nova.
      const versions = list.map((e) => e.loader.version).reverse();
      return { versions, recommended: pickStable(versions) };
    }, NONE);
  }
  if (loader === "forge") {
    const xml = await getText(`${FORGE_MAVEN}/maven-metadata.xml`, fetcher);
    const prefix = `${minecraftVersion}-`;
    const versions = parseMavenVersions(xml)
      .filter((v) => v.startsWith(prefix))
      .map((v) => v.slice(prefix.length))
      .reverse();
    const promos = await fetchRecommendedForge(minecraftVersion, fetcher).catch(() => null);
    return { versions, recommended: promos ?? versions[0] ?? null };
  }
  // NeoForge
  const prefix = neoForgePrefix(minecraftVersion);
  if (!prefix) {
    return { versions: [], recommended: null };
  }
  const xml = await getText(`${NEOFORGE_MAVEN}/maven-metadata.xml`, fetcher);
  const versions = parseMavenVersions(xml).filter((v) => v.startsWith(prefix)).reverse();
  return { versions, recommended: pickStable(versions) };
}

/** Perfil do Quilt para uma versão, em cache na pasta de versões como o Fabric. */
export async function loadQuiltProfile(
  dataDir: string,
  minecraftVersion: string,
  loaderVersion: string,
  fetcher: typeof fetch = fetch,
): Promise<VersionJson> {
  const id = `quilt-loader-${loaderVersion}-${minecraftVersion}`;
  const file = path.join(dataDir, "versions", id, `${id}.json`);
  try {
    return JSON.parse(await fs.readFile(file, "utf8")) as VersionJson;
  } catch (error) {
    if ((error as NodeJS.ErrnoException).code !== "ENOENT") {
      throw error;
    }
  }
  const text = await getText(
    `${QUILT_META}/versions/loader/${encodeURIComponent(minecraftVersion)}/${encodeURIComponent(loaderVersion)}/profile/json`,
    fetcher,
  );
  await fs.mkdir(path.dirname(file), { recursive: true });
  await fs.writeFile(file, text, "utf8");
  return JSON.parse(text) as VersionJson;
}

/** Instala o NeoForge (sempre com processadores, a partir do 1.20.2). Retorna o id da versão criada. */
export async function installNeoForge(opts: {
  dataDir: string;
  javaPath: string;
  neoForgeVersion: string;
  retries: number;
  timeoutMs: number;
  log: (line: string) => void;
  fetcher?: typeof fetch;
}): Promise<string> {
  const v = opts.neoForgeVersion;
  const installerDir = path.join(opts.dataDir, "neoforge");
  const installer = path.join(installerDir, `neoforge-${v}-installer.jar`);
  await new Downloader({ retries: opts.retries, timeoutMs: opts.timeoutMs, fetcher: opts.fetcher }).run("NeoForge", [
    { url: `${NEOFORGE_MAVEN}/${v}/neoforge-${v}-installer.jar`, dest: installer },
  ]);
  const profiles = path.join(opts.dataDir, "launcher_profiles.json");
  try {
    await fs.access(profiles);
  } catch {
    await fs.writeFile(profiles, JSON.stringify({ profiles: {} }), "utf8");
  }
  await runInstaller(opts.javaPath, installer, opts.dataDir, opts.log);
  const id = `neoforge-${v}`;
  try {
    await fs.access(path.join(opts.dataDir, "versions", id, `${id}.json`));
  } catch {
    throw new Error(`O instalador do NeoForge ${v} não criou a versão.`);
  }
  return id;
}

/** Lê o JSON de uma versão NeoForge já instalada. */
export async function loadNeoForgeProfile(dataDir: string, id: string): Promise<VersionJson> {
  return JSON.parse(await fs.readFile(path.join(dataDir, "versions", id, `${id}.json`), "utf8")) as VersionJson;
}

