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

export type ModSort = "relevance" | "downloads" | "follows" | "updated" | "newest";

export interface SearchOptions {
  /** Versão do Minecraft (filtro). Sem valor, não filtra por versão. */
  gameVersion?: string;
  /** Loader (filtro). Sem valor, não filtra por loader. */
  loader?: string;
  /** Categoria do Modrinth, como "optimization" ou "adventure". */
  category?: string;
  sort?: ModSort;
  offset?: number;
  limit?: number;
}

/** Monta a URL de busca com filtros de versão, loader, categoria e ordem. */
export function buildSearchUrl(query: string, options: SearchOptions): string {
  const facets: string[][] = [["project_type:mod"]];
  if (options.gameVersion) facets.push([`versions:${options.gameVersion}`]);
  if (options.loader) facets.push([`categories:${options.loader}`]);
  if (options.category) facets.push([`categories:${options.category}`]);
  const params = new URLSearchParams({
    query,
    facets: JSON.stringify(facets),
    index: options.sort ?? "relevance",
    limit: String(options.limit ?? 20),
    offset: String(options.offset ?? 0),
  });
  return `${MODRINTH_API}/search?${params.toString()}`;
}

export interface SearchResult {
  hits: ModSearchHit[];
  totalHits: number;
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

export async function searchMods(query: string, options: SearchOptions, fetcher: typeof fetch = fetch): Promise<SearchResult> {
  const data = await getJson<{ hits: Array<Record<string, unknown>>; total_hits?: number }>(buildSearchUrl(query, options), fetcher);
  const hits = data.hits.map((h) => ({
    projectId: String(h.project_id),
    slug: String(h.slug),
    title: String(h.title),
    description: String(h.description ?? ""),
    author: String(h.author ?? ""),
    iconUrl: typeof h.icon_url === "string" && h.icon_url !== "" ? h.icon_url : null,
    downloads: Number(h.downloads ?? 0),
  }));
  return { hits, totalHits: Number(data.total_hits ?? hits.length) };
}

/** Uma versão de um mod, para a lista de escolha (sem baixar nada). */
export interface ModVersionSummary {
  id: string;
  versionNumber: string;
  name: string;
  gameVersions: string[];
  loaders: string[];
  datePublished: string;
  /** Tipo de lançamento do Modrinth: release, beta ou alpha. */
  versionType: string;
}

/** Todas as versões de um projeto compatíveis com a versão e o loader, da mais nova para a mais antiga. */
export async function listModVersions(
  projectId: string,
  minecraftVersion: string,
  loader: string,
  fetcher: typeof fetch = fetch,
): Promise<ModVersionSummary[]> {
  const params = new URLSearchParams({
    loaders: JSON.stringify([loader]),
    game_versions: JSON.stringify([minecraftVersion]),
  });
  const list = await getJson<Array<Record<string, unknown>>>(`${MODRINTH_API}/project/${projectId}/version?${params}`, fetcher);
  return list.map((v) => ({
    id: String(v.id),
    versionNumber: String(v.version_number),
    name: String(v.name ?? v.version_number),
    gameVersions: (v.game_versions as string[]) ?? [],
    loaders: (v.loaders as string[]) ?? [],
    datePublished: String(v.date_published ?? ""),
    versionType: String(v.version_type ?? "release"),
  }));
}

/** Versão mais recente do projeto para o Minecraft e o loader pedidos. Null se não houver. */
/** Converte a resposta da API de versão no formato que o launcher usa para baixar. */
function toModVersion(first: Record<string, unknown>): ModVersion {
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

/** Versão mais recente do projeto para o Minecraft e o loader pedidos. Null se não houver. */
export async function findModVersion(
  projectId: string,
  minecraftVersion: string,
  loader: string,
  fetcher: typeof fetch = fetch,
): Promise<ModVersion | null> {
  const list = await listModVersions(projectId, minecraftVersion, loader, fetcher);
  const first = list[0];
  return first ? fetchModVersion(first.id, fetcher) : null;
}

/** Uma versão específica pelo id (para instalar a versão escolhida pelo jogador). */
export async function fetchModVersion(versionId: string, fetcher: typeof fetch = fetch): Promise<ModVersion> {
  return toModVersion(await getJson<Record<string, unknown>>(`${MODRINTH_API}/version/${encodeURIComponent(versionId)}`, fetcher));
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

/**
 * Começo do nome do jar até a versão ("fabric-api-0.102.0+1.21.jar" → "fabric-api-"), para reconhecer
 * o mesmo mod em outra versão. Vazio quando o nome não tem versão.
 */
export function modPrefix(fileName: string): string {
  return fileName.slice(0, fileName.search(/-\d/) + 1).toLowerCase();
}

/**
 * Jar ativo na pasta mods/ que é o mesmo mod de `fileName` (mesmo nome ou mesmo começo), colocado
 * pelo Yin, pelos mods de desempenho ou pela pessoa. Dois jars do mesmo mod impedem o jogo de abrir.
 */
export async function findSameModFile(gameDir: string, fileName: string): Promise<string | null> {
  const name = fileName.toLowerCase();
  const prefix = modPrefix(fileName);
  const files = await fs.readdir(path.join(gameDir, "mods")).catch(() => [] as string[]);
  return files.find((f) => {
    const lower = f.toLowerCase();
    return lower.endsWith(".jar") && (lower === name || (prefix !== "" && modPrefix(lower) === prefix));
  }) ?? null;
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
