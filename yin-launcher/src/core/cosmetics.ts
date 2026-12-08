import { promises as fs } from "node:fs";
import path from "node:path";

/**
 * Cosméticos do Yin Client dentro de uma instância. O launcher só troca a entrada "Cosmetics" do
 * perfil ativo; o resto do arquivo (HUD, módulos, teclas) fica como o client gravou.
 *
 * 1.8.9:        <jogo>/yinclient/profiles/<perfil>.json   {version, modules: {Cosmetics: {enabled, settings}}}
 * versões novas: <jogo>/config/yinclient/perfil*.json     {Cosmetics: {ligado, ...opções}}
 */

export type CosmeticValue = string | number | boolean;

export interface CosmeticsData {
  enabled: boolean;
  settings: Record<string, CosmeticValue>;
  /** O client retirou o acesso desta instalação aos cosméticos. */
  suspended: boolean;
  profile: string;
}

const PRESETS: Record<string, string> = {
  PvP: "pvp",
  BedWars: "bedwars",
  Desempenho: "desempenho",
  "Sobrevivência": "sobrevivencia",
  Minimalista: "limpo",
};
const PROFILE_NAME = /^[\p{L}\p{N} _-]{1,32}$/u;

type Json = Record<string, unknown>;

const object = (value: unknown): Json =>
  typeof value === "object" && value !== null && !Array.isArray(value) ? (value as Json) : {};

async function readText(file: string): Promise<string | null> {
  try {
    return await fs.readFile(file, "utf8");
  } catch (error) {
    if ((error as NodeJS.ErrnoException).code === "ENOENT") return null;
    throw error;
  }
}

async function readProfile(file: string): Promise<Json> {
  const text = await readText(file);
  if (text === null) return {};
  try {
    return object(JSON.parse(text));
  } catch {
    throw new Error("O perfil do Yin Client nesta instância está ilegível. Abra o jogo uma vez para ele se recuperar.");
  }
}

interface Location {
  classic: boolean;
  root: string;
  file: string;
  profile: string;
}

async function locate(gameDir: string, minecraftVersion: string): Promise<Location> {
  const classic = minecraftVersion === "1.8.9";
  if (classic) {
    const root = path.join(gameDir, "yinclient");
    let profile = "default";
    const state = await readText(path.join(root, "client.json"));
    if (state) {
      // O client guarda o nome do perfil em uso; um valor estranho volta ao padrão.
      const found = object(safeParse(state)).activeProfile;
      if (typeof found === "string" && PROFILE_NAME.test(found)) profile = found;
    }
    return { classic, root, profile, file: path.join(root, "profiles", `${profile}.json`) };
  }
  const root = path.join(gameDir, "config", "yinclient");
  const active = (await readText(path.join(root, "ativo.txt")))?.trim() ?? "";
  const preset = PRESETS[active];
  return {
    classic,
    root,
    profile: preset ? active : "Padrão",
    file: path.join(root, preset ? `perfil-${preset}.json` : "perfil.json"),
  };
}

function safeParse(text: string): unknown {
  try {
    return JSON.parse(text);
  } catch {
    return null;
  }
}

function primitives(source: Json): Record<string, CosmeticValue> {
  const out: Record<string, CosmeticValue> = {};
  for (const [key, value] of Object.entries(source)) {
    if (typeof value === "string" || typeof value === "number" || typeof value === "boolean") out[key] = value;
  }
  return out;
}

export async function readCosmetics(gameDir: string, minecraftVersion: string): Promise<CosmeticsData> {
  const at = await locate(gameDir, minecraftVersion);
  const root = await readProfile(at.file);
  const entry = object(at.classic ? object(root.modules).Cosmetics : root.Cosmetics);
  const settings = primitives(at.classic ? object(entry.settings) : entry);
  const enabled = (at.classic ? entry.enabled : entry.ligado) === true;
  delete settings.ligado;
  const suspended = (await readText(path.join(at.root, "cosmeticos-suspensos.txt"))) !== null;
  return { enabled, settings, suspended, profile: at.profile };
}

export async function writeCosmetics(
  gameDir: string,
  minecraftVersion: string,
  enabled: boolean,
  settings: Record<string, unknown>,
): Promise<void> {
  const at = await locate(gameDir, minecraftVersion);
  if ((await readText(path.join(at.root, "cosmeticos-suspensos.txt"))) !== null) {
    throw new Error("Os cosméticos estão suspensos nesta instalação.");
  }
  const changes = primitives(settings);
  if (Object.keys(changes).length > 64 || Object.entries(changes).some(([k, v]) => k.length > 64 || String(v).length > 64)) {
    throw new Error("Cosméticos em formato inesperado.");
  }
  const root = await readProfile(at.file);
  if (at.classic) {
    const modules = object(root.modules);
    const entry = object(modules.Cosmetics);
    entry.enabled = enabled;
    entry.settings = { ...object(entry.settings), ...changes };
    modules.Cosmetics = entry;
    root.version ??= 1;
    root.modules = modules;
  } else {
    root.Cosmetics = { ...object(root.Cosmetics), ...changes, ligado: enabled };
  }
  await fs.mkdir(path.dirname(at.file), { recursive: true });
  const temp = `${at.file}.tmp`;
  await fs.writeFile(temp, JSON.stringify(root, null, 2), "utf8");
  await fs.copyFile(at.file, at.classic ? `${at.file}.bak` : at.file.replace(/\.json$/, ".backup.json")).catch((error: NodeJS.ErrnoException) => {
    if (error.code !== "ENOENT") throw error;
  });
  await fs.rename(temp, at.file);
}
