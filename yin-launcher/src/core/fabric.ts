/**
 * Fabric Loader pela API oficial (meta.fabricmc.net). O perfil devolvido herda da
 * versão vanilla (`inheritsFrom`), então o núcleo resolve os dois como qualquer loader.
 */
import path from "node:path";
import { promises as fs } from "node:fs";
import type { VersionJson } from "./types.js";

export const FABRIC_META_URL = "https://meta.fabricmc.net/v2";

interface LoaderEntry {
  loader: { version: string; stable: boolean };
}

/** Versão estável mais recente do Fabric Loader para um Minecraft. Null se a versão não tiver Fabric. */
export async function fetchLatestFabricLoader(minecraftVersion: string, fetcher: typeof fetch = fetch): Promise<string | null> {
  const response = await fetcher(`${FABRIC_META_URL}/versions/loader/${encodeURIComponent(minecraftVersion)}`, {
    headers: { "User-Agent": "YinLauncher/0.1.0", Accept: "application/json" },
  });
  if (!response.ok) {
    throw new Error(`Fabric respondeu ${response.status}.`);
  }
  const list = (await response.json()) as LoaderEntry[];
  const stable = list.find((e) => e.loader.stable) ?? list[0];
  return stable ? stable.loader.version : null;
}

/**
 * Perfil do Fabric para uma versão e um loader. Fica salvo em versions/<id>/<id>.json,
 * então depois da primeira vez não precisa de rede.
 */
export async function loadFabricProfile(
  dataDir: string,
  minecraftVersion: string,
  loaderVersion: string,
  fetcher: typeof fetch = fetch,
): Promise<VersionJson> {
  const id = `fabric-loader-${loaderVersion}-${minecraftVersion}`;
  const file = path.join(dataDir, "versions", id, `${id}.json`);
  try {
    return JSON.parse(await fs.readFile(file, "utf8")) as VersionJson;
  } catch (error) {
    if ((error as NodeJS.ErrnoException).code !== "ENOENT") {
      throw error;
    }
  }
  const url = `${FABRIC_META_URL}/versions/loader/${encodeURIComponent(minecraftVersion)}/${encodeURIComponent(loaderVersion)}/profile/json`;
  const response = await fetcher(url, { headers: { "User-Agent": "YinLauncher/0.1.0", Accept: "application/json" } });
  if (!response.ok) {
    throw new Error(`Perfil do Fabric respondeu ${response.status}.`);
  }
  const text = await response.text();
  const json = JSON.parse(text) as VersionJson;
  await fs.mkdir(path.dirname(file), { recursive: true });
  await fs.writeFile(file, text, "utf8");
  return json;
}
