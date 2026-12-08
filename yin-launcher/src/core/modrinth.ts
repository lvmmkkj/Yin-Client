/**
 * Mods do Modrinth (API pública, sem chave). Cada pedido manda um User-Agent
 * identificando o launcher, como a documentação da API pede.
 */
import path from "node:path";
import { Downloader } from "./downloader.js";
import { promises as fs } from "node:fs";

export const MODRINTH_API = "https://api.modrinth.com/v2";
const USER_AGENT = "YinLauncher/0.1.0";

export interface ModSearchHit {
  projectId: string;
  slug: string;
  title: string;
  description: string;
  author: string;
  iconUrl: string | null;
  downloads: number;
}

export interface ModFile {
  fileName: string;
  url: string;
  sha1: string;
  size: number;
  primary: boolean;
}

export interface ModVersion {
  id: string;
  projectId: string;
  versionNumber: string;
  files: ModFile[];
  dependencies: Array<{ projectId: string | null; dependencyType: string }>;
}

/** Registro de um mod instalado pelo launcher, guardado em yin-mods.json na pasta da instância. */
export interface InstalledMod {
  projectId: string;
  title: string;
  versionNumber: string;
  fileName: string;
  /** Verdadeiro quando entrou só porque outro mod precisava dele. */
  dependency: boolean;
  /** Ícone do projeto no Modrinth. Null para registros antigos ou projetos sem ícone. */
  iconUrl?: string | null;
  /** Falso quando o jar está desativado (renomeado para .disabled). Ausente conta como ativo. */
  enabled?: boolean;
}

/** Caminho do arquivo do mod conforme o estado: ativo usa o nome original, desativado ganha .disabled. */
export function installedFileName(mod: Pick<InstalledMod, "fileName" | "enabled">): string {
  return mod.enabled === false ? `${mod.fileName}.disabled` : mod.fileName;
}

/** Monta a URL de busca com os filtros de versão do Minecraft, loader e tipo de projeto. */
export function buildSearchUrl(query: string, minecraftVersion: string, loader: string, offset = 0, limit = 20): string {
  const facets = [[`versions:${minecraftVersion}`], [`categories:${loader}`], ["project_type:mod"]];
  const params = new URLSearchParams({
    query,
    facets: JSON.stringify(facets),
    index: "relevance",
    limit: String(limit),
    offset: String(offset),
  });
  return `${MODRINTH_API}/search?${params.toString()}`;
}

/** Escolhe o arquivo principal de uma versão (o marcado como primary, ou o primeiro). */
export function pickModFile(version: ModVersion): ModFile | null {
  return version.files.find((f) => f.primary) ?? version.files[0] ?? null;
}

async function getJson<T>(url: string, fetcher: typeof fetch): Promise<T> {
  const response = await fetcher(url, { headers: { "User-Agent": USER_AGENT, Accept: "application/json" } });
  if (!response.ok) {
    throw new Error(`Modrinth respondeu ${response.status}.`);
  }
  return (await response.json()) as T;
}

export async function searchMods(
  query: string,
  minecraftVersion: string,
  loader: string,
  fetcher: typeof fetch = fetch,
): Promise<ModSearchHit[]> {
  const data = await getJson<{ hits: Array<Record<string, unknown>> }>(buildSearchUrl(query, minecraftVersion, loader), fetcher);
  return data.hits.map((h) => ({
    projectId: String(h.project_id),
    slug: String(h.slug),
    title: String(h.title),
    description: String(h.description ?? ""),
    author: String(h.author ?? ""),
    iconUrl: typeof h.icon_url === "string" && h.icon_url !== "" ? h.icon_url : null,
    downloads: Number(h.downloads ?? 0),
  }));
}

/** Versão mais recente do projeto para o Minecraft e o loader pedidos. Null se não houver. */
export async function findModVersion(
  projectId: string,
  minecraftVersion: string,
  loader: string,
  fetcher: typeof fetch = fetch,
): Promise<ModVersion | null> {
  const params = new URLSearchParams({
    loaders: JSON.stringify([loader]),
    game_versions: JSON.stringify([minecraftVersion]),
  });
  const list = await getJson<Array<Record<string, unknown>>>(`${MODRINTH_API}/project/${projectId}/version?${params}`, fetcher);
  const first = list[0];
  if (!first) {
    return null;
  }
  return {
    id: String(first.id),
    projectId: String(first.project_id),
    versionNumber: String(first.version_number),
    files: (first.files as Array<Record<string, unknown>>).map((f) => ({
      fileName: String(f.filename),
      url: String(f.url),
      sha1: String((f.hashes as Record<string, string>).sha1),
      size: Number(f.size),
      primary: f.primary === true,
    })),
    dependencies: ((first.dependencies as Array<Record<string, unknown>>) ?? []).map((d) => ({
      projectId: typeof d.project_id === "string" ? d.project_id : null,
      dependencyType: String(d.dependency_type),
    })),
  };
}

/** Título e ícone de um projeto (para a lista de instalados). */
export async function fetchProjectInfo(
  projectId: string,
  fetcher: typeof fetch = fetch,
): Promise<{ title: string; iconUrl: string | null }> {
  const data = await getJson<{ title: string; icon_url?: string | null }>(`${MODRINTH_API}/project/${projectId}`, fetcher);
  return { title: data.title, iconUrl: typeof data.icon_url === "string" && data.icon_url !== "" ? data.icon_url : null };
}

const MODS_RECORD = "yin-mods.json";

export async function readInstalledMods(gameDir: string): Promise<InstalledMod[]> {
  try {
    return JSON.parse(await fs.readFile(path.join(gameDir, MODS_RECORD), "utf8")) as InstalledMod[];
  } catch (error) {
    if ((error as NodeJS.ErrnoException).code === "ENOENT") {
      return [];
    }
    throw error;
  }
}

export async function writeInstalledMods(gameDir: string, mods: InstalledMod[]): Promise<void> {
  await fs.mkdir(gameDir, { recursive: true });
  await fs.writeFile(path.join(gameDir, MODS_RECORD), JSON.stringify(mods, null, 2), "utf8");
}

/**
 * Baixa o arquivo do mod para a pasta mods/ da instância, validando o sha1.
 * Retorna o nome do arquivo gravado.
 */
export async function downloadModFile(gameDir: string, file: ModFile, retries: number, timeoutMs: number): Promise<string> {
  const dest = path.join(gameDir, "mods", file.fileName);
  await new Downloader({ retries, timeoutMs }).run("Mods", [
    { url: file.url, dest, sha1: file.sha1, size: file.size },
  ]);
  return file.fileName;
}

/** Remove o jar de um mod da pasta mods/, ativo ou desativado (ignora se já não existir). */
export async function removeModFile(gameDir: string, fileName: string): Promise<void> {
  await fs.rm(path.join(gameDir, "mods", fileName), { force: true });
  await fs.rm(path.join(gameDir, "mods", `${fileName}.disabled`), { force: true });
}

/** Ativa ou desativa o jar renomeando entre o nome original e o nome com .disabled. */
export async function setModFileEnabled(gameDir: string, mod: InstalledMod, enabled: boolean): Promise<void> {
  const from = path.join(gameDir, "mods", installedFileName(mod));
  const to = path.join(gameDir, "mods", enabled ? mod.fileName : `${mod.fileName}.disabled`);
  if (from === to) {
    return;
  }
  await fs.rename(from, to);
}
