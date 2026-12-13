import type { YinManifest } from "./types.js";
import { fabricApiUrl, YIN_EDITIONS } from "./yinEditions.js";

/** A última release do Yin-Client no GitHub é a fonte dos jars e das somas. */
export const YIN_RELEASE_URL = "https://api.github.com/repos/lvmmkkj/Yin-Client/releases/latest";
const DOWNLOAD_BASE = "https://github.com/lvmmkkj/Yin-Client/releases/download/";
const TIMEOUT_MS = 8000;

export type YinStatus =
  | { kind: "ok"; manifest: YinManifest; source: "remote" }
  | { kind: "fallback"; manifest: YinManifest; source: "local"; reason: string }
  | { kind: "unavailable"; reason: string };

export class YinClientConnector {
  constructor(
    private readonly releaseUrl: string = YIN_RELEASE_URL,
    private readonly fetcher: typeof fetch = fetch,
    private readonly localFallback?: YinManifest,
  ) {}

  /**
   * Lê a última release com timeout curto. Em resposta de erro, falta de rede ou
   * dados inesperados, usa o manifesto local (se houver) e informa o motivo.
   */
  async loadManifest(): Promise<YinStatus> {
    const controller = new AbortController();
    const timer = setTimeout(() => controller.abort(), TIMEOUT_MS);
    try {
      const res = await this.fetcher(this.releaseUrl, {
        signal: controller.signal,
        headers: { Accept: "application/vnd.github+json", "User-Agent": "YinLauncher/0.1.0" },
      });
      if (!res.ok) {
        return this.fallback(`O GitHub respondeu ${res.status} ao procurar o Yin-Client.`);
      }
      const manifest = manifestFromRelease(await res.json());
      if (!manifest) {
        return this.fallback("A release do Yin-Client não tem os arquivos esperados.");
      }
      return { kind: "ok", manifest, source: "remote" };
    } catch (error) {
      const reason = error instanceof Error && error.name === "AbortError"
        ? "Tempo esgotado ao falar com o GitHub."
        : "Sem conexão com o GitHub.";
      return this.fallback(reason);
    } finally {
      clearTimeout(timer);
    }
  }

  private fallback(reason: string): YinStatus {
    if (this.localFallback) {
      return { kind: "fallback", manifest: this.localFallback, source: "local", reason };
    }
    return { kind: "unavailable", reason };
  }
}

/**
 * Monta o manifesto a partir da release: um jar por versão do Minecraft, aceito
 * só com soma sha256 publicada e endereço dentro das releases do próprio projeto.
 */
export function manifestFromRelease(release: unknown): YinManifest | null {
  const data = release as { tag_name?: unknown; name?: unknown; assets?: unknown } | null;
  const tag = typeof data?.tag_name === "string" ? data.tag_name : "";
  if (!/^v\d+(\.\d+)+$/.test(tag) || !Array.isArray(data?.assets)) {
    return null;
  }
  const version = tag.slice(1);
  const minecraft: YinManifest["minecraft"] = {};
  for (const asset of data.assets as Array<Record<string, unknown> | null>) {
    const name = typeof asset?.name === "string" ? asset.name : "";
    const url = typeof asset?.browser_download_url === "string" ? asset.browser_download_url : "";
    const sha256 = /^sha256:([a-f0-9]{64})$/i.exec(typeof asset?.digest === "string" ? asset.digest : "")?.[1];
    if (!sha256 || url !== `${DOWNLOAD_BASE}${tag}/${name}`) {
      continue;
    }
    const modern = /^yinclient-fabric-(\d+(?:\.\d+)+)-\d+(?:\.\d+)+\.jar$/.exec(name)?.[1];
    const game = name === `yinclient-${version}.jar` ? "1.8.9" : modern;
    const edition = game ? YIN_EDITIONS[game] : undefined;
    if (!game || !edition) {
      continue;
    }
    minecraft[game] = {
      jar: url,
      sha256,
      loader: edition.loader,
<<<<<<< HEAD
      extras: edition.fabricApi ? [{ path: fabricApiUrl(edition.fabricApi.version), sha256: edition.fabricApi.sha256 }] : [],
=======
      extras: edition.fabricApi ? [{ path: fabricApiUrl(edition.fabricApi.version), ...(edition.fabricApi.sha256 ? { sha256: edition.fabricApi.sha256 } : {}) }] : [],
>>>>>>> 1f79848 (Novas versões adicionadas ao launcher)
    };
  }
  if (Object.keys(minecraft).length === 0) {
    return null;
  }
  return { version, notes: typeof data.name === "string" ? data.name : undefined, minecraft };
}

/** Validação estrutural de um manifesto (sem dependências externas). */
export function isYinManifest(value: unknown): value is YinManifest {
  if (typeof value !== "object" || value === null) {
    return false;
  }
  const v = value as Record<string, unknown>;
  if (typeof v.version !== "string" || typeof v.minecraft !== "object" || v.minecraft === null) {
    return false;
  }
  return Object.values(v.minecraft as Record<string, unknown>).every((build) => {
    if (typeof build !== "object" || build === null) {
      return false;
    }
    const b = build as Record<string, unknown>;
    return typeof b.jar === "string" && typeof b.sha256 === "string" && /^[a-f0-9]{64}$/i.test(b.sha256) &&
      (b.loader === "vanilla" || b.loader === "forge" || b.loader === "fabric");
  });
}
