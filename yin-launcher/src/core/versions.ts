import path from "node:path";
import { Downloader, type DownloaderOptions } from "./downloader.js";
import { evaluateRules, currentContext, type RuleContext } from "./rules.js";
import type { ArgumentValue, AssetIndex, Library, VersionCatalog, VersionJson, VersionManifest, VersionManifestEntry } from "./types.js";
import { promises as fs } from "node:fs";

export const MOJANG_MANIFEST_URL = "https://piston-meta.mojang.com/mc/game/version_manifest_v2.json";
export const ASSET_BASE_URL = "https://resources.download.minecraft.net";
export const LIBRARIES_DEFAULT_URL = "https://libraries.minecraft.net/";

/** Atalhos das versões mais jogadas. Os ids reais vêm do manifesto oficial. */
export const POPULAR_VERSIONS = ["1.8.9", "1.16.5", "1.18.2", "1.19.4", "1.20.1", "1.20.4", "1.21", "1.21.1", "1.21.4", "1.21.6", "1.21.7", "1.21.8", "1.21.9", "1.21.10", "1.21.11", "26.1", "26.4"] as const;

export async function fetchVersionManifest(fetcher: typeof fetch = fetch): Promise<VersionManifest> {
  const res = await fetcher(MOJANG_MANIFEST_URL);
  if (!res.ok) {
    throw new Error(`Manifesto de versões respondeu ${res.status}`);
  }
  return (await res.json()) as VersionManifest;
}

/** Procura uma versão pelo id no manifesto. Retorna null se não existir. */
export function findVersion(manifest: VersionManifest, id: string): VersionManifestEntry | null {
  return manifest.versions.find((v) => v.id === id) ?? null;
}

/** Baixa o JSON de uma versão e valida o sha1 declarado no manifesto. */
export async function fetchVersionJson(entry: VersionManifestEntry, cacheDir: string, fetcher: typeof fetch = fetch): Promise<VersionJson> {
  const file = path.join(cacheDir, "versions", entry.id, `${entry.id}.json`);
  await new Downloader({ fetcher, retries: 2 }).run("Metadados da versão", [
    { url: entry.url, dest: file, sha1: entry.sha1 },
  ]);
  return JSON.parse(await fs.readFile(file, "utf8")) as VersionJson;
}

/**
 * Resolve `inheritsFrom` (usado por loaders como Fabric/Forge) mesclando o JSON
 * filho sobre o pai. Bibliotecas e argumentos são somados; os campos simples do
 * filho prevalecem.
 */
export async function resolveVersion(
  json: VersionJson,
  loadParent: (id: string) => Promise<VersionJson>,
): Promise<VersionJson> {
  if (!json.inheritsFrom) {
    return json;
  }
  const parent = await resolveVersion(await loadParent(json.inheritsFrom), loadParent);
  return {
    ...parent,
    ...json,
    libraries: [...parent.libraries, ...json.libraries],
    arguments: parent.arguments || json.arguments
      ? {
          game: [...(parent.arguments?.game ?? []), ...(json.arguments?.game ?? [])],
          jvm: [...(parent.arguments?.jvm ?? []), ...(json.arguments?.jvm ?? [])],
        }
      : undefined,
    downloads: json.downloads ?? parent.downloads,
  };
}

/** Caminho Maven de uma biblioteca "grupo:artefato:versão[:classificador]". */
export function mavenPath(name: string): string {
  const [group, artifact, version, classifier] = name.split(":") as [string, string, string, string | undefined];
  const file = classifier ? `${artifact}-${version}-${classifier}.jar` : `${artifact}-${version}.jar`;
  return `${group!.replace(/\./g, "/")}/${artifact}/${version}/${file}`;
}

export interface ResolvedLibrary {
  path: string;
  url: string;
  sha1?: string;
  size?: number;
  /** Verdadeiro para JARs de natives que precisam ser extraídos. */
  native: boolean;
  exclude: string[];
}

/** Lista as bibliotecas que valem para o sistema atual (regras + natives). */
export function selectLibraries(libs: Library[], ctx: RuleContext = currentContext()): ResolvedLibrary[] {
  const out: ResolvedLibrary[] = [];
  for (const lib of libs) {
    if (!evaluateRules(lib.rules, ctx)) {
      continue;
    }
    const nativeKey = lib.natives?.[ctx.osName]?.replace("${arch}", ctx.arch === "x64" ? "64" : "32");
    if (nativeKey && lib.downloads?.classifiers?.[nativeKey]) {
      const c = lib.downloads.classifiers[nativeKey]!;
      out.push({ path: c.path, url: c.url, sha1: c.sha1, size: c.size, native: true, exclude: lib.extract?.exclude ?? [] });
      continue;
    }
    if (nativeKey) {
      continue;
    }
    const artifact = lib.downloads?.artifact;
    if (artifact) {
      out.push({ path: artifact.path, url: artifact.url, sha1: artifact.sha1, size: artifact.size, native: false, exclude: [] });
    } else {
      // Sem download nem URL: o launcher oficial usa o repositório da Mojang como padrão.
      const p = mavenPath(lib.name);
      const base = (lib.url ?? LIBRARIES_DEFAULT_URL).replace(/\/?$/, "/");
      out.push({ path: p, url: `${base}${p}`, native: false, exclude: [] });
    }
  }
  return out;
}

/** Baixa o cliente, as bibliotecas e os assets, e retorna o caminho do client.jar. */
export async function downloadGameFiles(
  json: VersionJson,
  opts: { cacheDir: string; fetcher?: typeof fetch; concurrency?: number; retries?: number; timeoutMs?: number; onProgress?: DownloaderOptions["onProgress"] },
): Promise<{ clientJar: string; libraries: ResolvedLibrary[]; assetsDir: string; legacyAssets?: LegacyAssets }> {
  const fetcher = opts.fetcher ?? fetch;
  const downloader = new Downloader({
    fetcher,
    concurrency: opts.concurrency ?? 8,
    retries: opts.retries,
    timeoutMs: opts.timeoutMs,
    onProgress: opts.onProgress,
  });
  const clientJar = path.join(opts.cacheDir, "versions", json.id, `${json.id}.jar`);
  const libraries = selectLibraries(json.libraries);
  const libRoot = path.join(opts.cacheDir, "libraries");

  await downloader.run("Cliente", [{ url: json.downloads.client.url, dest: clientJar, sha1: json.downloads.client.sha1 }]);
  await downloader.run(
    "Bibliotecas",
    libraries.map((lib) => ({ url: lib.url, dest: path.join(libRoot, lib.path), sha1: lib.sha1, size: lib.size })),
  );

  const assetsDir = path.join(opts.cacheDir, "assets");
  const indexFile = path.join(assetsDir, "indexes", `${json.assetIndex.id}.json`);
  await downloader.run("Índice de assets", [{ url: json.assetIndex.url, dest: indexFile, sha1: json.assetIndex.sha1 }]);
  const index = JSON.parse(await fs.readFile(indexFile, "utf8")) as AssetIndex;
  const objects = Object.values(index.objects).map((o) => ({
    url: `${ASSET_BASE_URL}/${o.hash.slice(0, 2)}/${o.hash}`,
    dest: path.join(assetsDir, "objects", o.hash.slice(0, 2), o.hash),
    sha1: o.hash,
    size: o.size,
  }));
  await downloader.run("Assets", objects);
  if (!index.virtual && !index.map_to_resources) {
    return { clientJar, libraries, assetsDir };
  }
  const virtualDir = path.join(assetsDir, "virtual", json.assetIndex.id);
  await copyByName(index, assetsDir, virtualDir);
  return { clientJar, libraries, assetsDir, legacyAssets: { dir: virtualDir, mapToResources: index.map_to_resources === true } };
}

/** Assets das versões antigas, que o jogo lê pelo nome do arquivo e não pelo hash. */
export interface LegacyAssets {
  dir: string;
  /** Antes da 1.6 o jogo procura os arquivos em <instância>/resources. */
  mapToResources: boolean;
}

/** Copia cada asset de objects/ para `target` com o nome original; pula o que já existe com o mesmo tamanho. */
export async function copyByName(index: AssetIndex, assetsDir: string, target: string): Promise<void> {
  const root = path.resolve(target);
  for (const [name, o] of Object.entries(index.objects)) {
    const dest = path.resolve(root, name);
    if (!dest.startsWith(root + path.sep)) continue;
    const current = await fs.stat(dest).catch(() => null);
    if (current?.size === o.size) continue;
    await fs.mkdir(path.dirname(dest), { recursive: true });
    await fs.copyFile(path.join(assetsDir, "objects", o.hash.slice(0, 2), o.hash), dest);
  }
}

/** Argumentos do jogo/JVM em texto, a partir do formato novo (arguments) ou do antigo (minecraftArguments). */
export function expandArguments(values: ArgumentValue[] | undefined, ctx: RuleContext = currentContext()): string[] {
  const out: string[] = [];
  for (const value of values ?? []) {
    if (typeof value === "string") {
      out.push(value);
      continue;
    }
    if (!evaluateRules(value.rules, ctx)) {
      continue;
    }
    out.push(...(Array.isArray(value.value) ? value.value : [value.value]));
  }
  return out;
}

const POPULAR_SET = new Set<string>(POPULAR_VERSIONS);

function catalogFromManifest(manifest: VersionManifest, source: "remote" | "cache"): VersionCatalog {
  return {
    versions: manifest.versions.map((entry) => ({
      id: entry.id,
      type: entry.type,
      releaseTime: entry.releaseTime,
      popular: POPULAR_SET.has(entry.id),
    })),
    latest: manifest.latest,
    source,
  };
}

/**
 * Carrega o catálogo completo de versões da Mojang com cache em disco e fallback
 * para as versões populares caso o launcher esteja offline sem cache prévio.
 */
export async function loadVersionCatalog(cacheDir: string, fetcher: typeof fetch = fetch): Promise<VersionCatalog> {
  const cacheFile = path.join(cacheDir, "version_manifest_v2.json");
  const controller = new AbortController();
  const timer = setTimeout(() => controller.abort(), 8000);
  try {
    const res = await fetcher(MOJANG_MANIFEST_URL, { signal: controller.signal });
    if (!res.ok) {
      throw new Error(`Manifesto de versões respondeu ${res.status}`);
    }
    const manifest = (await res.json()) as VersionManifest;
    if (!Array.isArray(manifest.versions) || manifest.versions.length === 0) {
      throw new Error("Manifesto de versões vazio.");
    }
    await fs.mkdir(path.dirname(cacheFile), { recursive: true });
    await fs.writeFile(cacheFile, JSON.stringify(manifest), "utf8").catch(() => undefined);
    return catalogFromManifest(manifest, "remote");
  } catch {
    try {
      const cached = JSON.parse(await fs.readFile(cacheFile, "utf8")) as VersionManifest;
      if (Array.isArray(cached.versions) && cached.versions.length > 0) {
        return catalogFromManifest(cached, "cache");
      }
    } catch {
      // Sem cache válido: cai para a lista embutida.
    }
    return {
      versions: POPULAR_VERSIONS.map((id) => ({
        id,
        type: "release" as const,
        releaseTime: "",
        popular: true,
      })),
      latest: { release: POPULAR_VERSIONS[POPULAR_VERSIONS.length - 1]!, snapshot: "" },
      source: "fallback",
    };
  } finally {
    clearTimeout(timer);
  }
}
