import path from "node:path";
import { Downloader } from "./downloader.js";

const LATEST = "https://api.github.com/repos/lvmmkkj/Yin-Client/releases/latest";
const DOWNLOADS = "https://github.com/lvmmkkj/Yin-Client/releases/download/";
export const INSTALLER_NAME = "YinLauncher-Instalador.exe";

export interface LauncherUpdate {
  version: string;
  url: string;
  sha256: string;
}

/** Compara número a número: 0.10.0 é mais nova que 0.9.1. */
export function isNewerVersion(candidate: string, current: string): boolean {
  const a = candidate.split(".").map(Number);
  const b = current.split(".").map(Number);
  for (let i = 0; i < Math.max(a.length, b.length); i++) {
    const diff = (a[i] ?? 0) - (b[i] ?? 0);
    if (diff !== 0) return diff > 0;
  }
  return false;
}

/**
 * Lê a última versão publicada. O instalador vem com o rótulo "Yin Launcher x.y.z" e a soma sha256 que o
 * GitHub calcula; sem os dois, ou com endereço fora do repositório, não há atualização.
 */
export function updateFromRelease(release: unknown, current: string): LauncherUpdate | null {
  const assets = (release as { assets?: unknown } | null)?.assets;
  if (!Array.isArray(assets)) return null;
  const asset = assets.find((a) => a?.name === INSTALLER_NAME);
  const version = /^Yin Launcher (\d+\.\d+\.\d+)$/.exec(String(asset?.label ?? ""))?.[1];
  const sha256 = /^sha256:([0-9a-f]{64})$/i.exec(String(asset?.digest ?? ""))?.[1];
  const url = String(asset?.browser_download_url ?? "");
  if (!version || !sha256 || !url.startsWith(DOWNLOADS) || !isNewerVersion(version, current)) return null;
  return { version, url, sha256 };
}

export async function findLauncherUpdate(current: string, fetcher: typeof fetch = fetch): Promise<LauncherUpdate | null> {
  const response = await fetcher(LATEST, {
    headers: { Accept: "application/vnd.github+json", "User-Agent": "YinLauncher" },
    signal: AbortSignal.timeout(10_000),
  });
  return response.ok ? updateFromRelease(await response.json(), current) : null;
}

/** Baixa o instalador e confere a soma. Devolve o caminho do arquivo. */
export async function downloadLauncherUpdate(update: LauncherUpdate, dir: string): Promise<string> {
  const dest = path.join(dir, INSTALLER_NAME);
  await new Downloader({ timeoutMs: 180_000 }).run("Atualização do launcher", [{ url: update.url, dest, sha256: update.sha256 }]);
  return dest;
}
