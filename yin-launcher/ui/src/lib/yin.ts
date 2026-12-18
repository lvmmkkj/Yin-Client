import type { LoaderId } from "./bridge";
import { api } from "./bridge";
import { LOADER_LABEL } from "./util";

/** Versões que o Yin Client suporta e o loader que cada uma usa (igual ao núcleo do launcher). */
export const YIN_VERSIONS: Record<string, "forge" | "fabric"> = {
  "1.8.9": "forge",
  "1.20.1": "fabric",
  "1.20.4": "fabric",
  "1.21": "fabric",
  "1.21.1": "fabric",
  "1.21.4": "fabric",
  "1.21.6": "fabric",
  "1.21.7": "fabric",
  "1.21.8": "fabric",
  "1.21.9": "fabric",
  "1.21.10": "fabric",
  "1.21.11": "fabric",
  "26.1": "fabric",
  "26.4": "fabric",
};

/** Se o Yin Client pode rodar nessa versão e loader, e o texto de ajuda da chave. */
export function yinHint(version: string, loader: string): { possible: boolean; hint: string } {
  const needed = YIN_VERSIONS[version];
  const possible = needed !== undefined && (loader === "vanilla" || loader === needed);
  const base = needed === "forge" ? "Forge" : "Fabric";
  const hint = !needed
    ? `O Yin Client ainda não existe para a ${version}.`
    : !possible
      ? `Na ${version} ele roda em Vanilla ou ${base}, não em ${LOADER_LABEL[loader as keyof typeof LOADER_LABEL] ?? loader}.`
      : loader === "vanilla"
        ? `HUD, cosméticos e otimizações sem instalar outros mods. Por baixo, o launcher usa o ${base} para carregar o client.`
        : `HUD, cosméticos e otimizações junto com os seus mods ${base}.`;
  return { possible, hint };
}

export const LOADER_NAME: Record<LoaderId, string> = { fabric: "Fabric", forge: "Forge", neoforge: "NeoForge", quilt: "Quilt" };
export const LOADER_IDS = Object.keys(LOADER_NAME) as LoaderId[];

export interface LoaderChoice {
  loader: LoaderId | null;
  version: string;
}

export function installLoader(instanceId: string, loader: LoaderId, version: string) {
  const install = {
    fabric: () => api.installFabric(instanceId, version),
    forge: () => api.installForge(instanceId, version),
    neoforge: () => api.installNeoForge(instanceId, version),
    quilt: () => api.installQuilt(instanceId, version),
  }[loader];
  return install();
}

export function instanceLoader(instance: { fabricLoaderVersion?: string | null; quiltLoaderVersion?: string | null; neoforgeVersionId?: string | null; forgeVersionId?: string | null }): LoaderId | null {
  if (instance.fabricLoaderVersion) return "fabric";
  if (instance.quiltLoaderVersion) return "quilt";
  if (instance.neoforgeVersionId) return "neoforge";
  if (instance.forgeVersionId) return "forge";
  return null;
}
