import type { YinManifest } from "./types.js";

/** Base pública do Yin-Client. Pode ser trocada nas configurações do launcher. */
export const DEFAULT_YIN_BASE = "https://lvmmkkj.github.io/Yin-Client/";
export const YIN_MANIFEST_PATH = "launcher/manifest.json";
const TIMEOUT_MS = 5000;

export type YinStatus =
  | { kind: "ok"; manifest: YinManifest; source: "remote" }
  | { kind: "fallback"; manifest: YinManifest; source: "local"; reason: string }
  | { kind: "unavailable"; reason: string };

export class YinClientConnector {
  constructor(
    private readonly baseUrl: string = DEFAULT_YIN_BASE,
    private readonly fetcher: typeof fetch = fetch,
    private readonly localFallback?: YinManifest,
  ) {}

  /** URL absoluta de um caminho relativo à base do site. */
  resolve(path: string): string {
    const base = this.baseUrl.endsWith("/") ? this.baseUrl : `${this.baseUrl}/`;
    return new URL(path.replace(/^\/+/, ""), base).toString();
  }

  /**
   * Busca o manifesto remoto com timeout curto. Se o site responder 404, der
   * erro de rede ou o JSON for inválido, usa o manifesto local (se houver) e
   * informa o motivo, sem lançar erro.
   */
  async loadManifest(): Promise<YinStatus> {
    const url = this.resolve(YIN_MANIFEST_PATH);
    const controller = new AbortController();
    const timer = setTimeout(() => controller.abort(), TIMEOUT_MS);
    try {
      const res = await this.fetcher(url, { signal: controller.signal, headers: { Accept: "application/json" } });
      if (!res.ok) {
        return this.fallback(`O manifesto do Yin-Client respondeu ${res.status}.`);
      }
      const data: unknown = await res.json();
      if (!isYinManifest(data)) {
        return this.fallback("O manifesto do Yin-Client está em formato inválido.");
      }
      return { kind: "ok", manifest: data, source: "remote" };
    } catch (error) {
      const reason = error instanceof Error && error.name === "AbortError"
        ? "Tempo esgotado ao falar com o Yin-Client."
        : "Sem conexão com o Yin-Client.";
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

/** Validação estrutural do manifesto remoto (sem dependências externas). */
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
