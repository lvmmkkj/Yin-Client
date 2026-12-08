/**
 * Forge pelo instalador oficial (modo `--installClient`). O instalador grava a versão em
 * versions/<id>/ e as bibliotecas em libraries/ da pasta de dados, o mesmo layout que o
 * núcleo já usa. Depois disso, a versão herda da vanilla como qualquer outro loader.
 */
import path from "node:path";
import { spawn } from "node:child_process";
import { promises as fs } from "node:fs";
import { Downloader } from "./downloader.js";
import { extractNatives } from "./zip.js";
import { mavenPath } from "./versions.js";
import type { VersionJson } from "./types.js";

export const FORGE_PROMOS_URL = "https://files.minecraftforge.net/net/minecraftforge/forge/promotions_slim.json";
const USER_AGENT = "YinLauncher/0.1.0";

/** Versão do Forge recomendada (ou a mais recente, se não houver recomendada) para um Minecraft. */
export async function fetchRecommendedForge(minecraftVersion: string, fetcher: typeof fetch = fetch): Promise<string | null> {
  const response = await fetcher(FORGE_PROMOS_URL, { headers: { "User-Agent": USER_AGENT } });
  if (!response.ok) {
    throw new Error(`Forge respondeu ${response.status}.`);
  }
  const promos = ((await response.json()) as { promos: Record<string, string> }).promos;
  return promos[`${minecraftVersion}-recommended`] ?? promos[`${minecraftVersion}-latest`] ?? null;
}

/**
 * Endereço do instalador. Versões antigas (ex.: 1.8.9) têm o Minecraft repetido no fim
 * do nome; as novas não. Usa a forma que existir no servidor do Forge.
 */
export async function resolveForgeInstallerUrl(
  minecraftVersion: string,
  forgeVersion: string,
  fetcher: typeof fetch = fetch,
): Promise<string> {
  const candidates = [`${minecraftVersion}-${forgeVersion}`, `${minecraftVersion}-${forgeVersion}-${minecraftVersion}`];
  for (const full of candidates) {
    const url = `https://maven.minecraftforge.net/net/minecraftforge/forge/${full}/forge-${full}-installer.jar`;
    const response = await fetcher(url, { method: "HEAD", headers: { "User-Agent": USER_AGENT } });
    if (response.ok) {
      return url;
    }
  }
  throw new Error(`Não encontrei o instalador do Forge ${forgeVersion} para o Minecraft ${minecraftVersion}.`);
}

/** Id da versão que o instalador cria. Ex.: 1.20.1-forge-47.4.28 ou 1.8.9-forge1.8.9-11.15.1.2318-1.8.9. */
export async function findInstalledForgeId(dataDir: string, minecraftVersion: string, forgeVersion: string): Promise<string> {
  const versionsDir = path.join(dataDir, "versions");
  const entries = await fs.readdir(versionsDir);
  const matches = entries.filter((name) => name.includes("forge") && name.includes(forgeVersion) && name.startsWith(minecraftVersion));
  for (const name of matches) {
    try {
      await fs.access(path.join(versionsDir, name, `${name}.json`));
      return name;
    } catch {
      // Pasta sem JSON: não é a versão instalada.
    }
  }
  throw new Error(`O instalador do Forge ${forgeVersion} não criou a versão para o Minecraft ${minecraftVersion}.`);
}

/**
 * Baixa o instalador do Forge e roda `--installClient` na pasta de dados.
 * Retorna o id da versão instalada. `log` recebe as linhas do instalador.
 */
export async function installForge(opts: {
  dataDir: string;
  javaPath: string;
  minecraftVersion: string;
  forgeVersion: string;
  retries: number;
  timeoutMs: number;
  log: (line: string) => void;
  fetcher?: typeof fetch;
}): Promise<string> {
  const installerDir = path.join(opts.dataDir, "forge");
  const installer = path.join(installerDir, `forge-${opts.minecraftVersion}-${opts.forgeVersion}-installer.jar`);
  const url = await resolveForgeInstallerUrl(opts.minecraftVersion, opts.forgeVersion, opts.fetcher);
  await new Downloader({ retries: opts.retries, timeoutMs: opts.timeoutMs, fetcher: opts.fetcher }).run("Forge", [
    { url, dest: installer },
  ]);

  // O instalador exige launcher_profiles.json na pasta de destino.
  const profiles = path.join(opts.dataDir, "launcher_profiles.json");
  try {
    await fs.access(profiles);
  } catch {
    await fs.writeFile(profiles, JSON.stringify({ profiles: {} }), "utf8");
  }

  // Lê o install_profile.json de dentro do instalador para decidir o caminho.
  const extracted = path.join(installerDir, `extract-${opts.minecraftVersion}-${opts.forgeVersion}`);
  await fs.rm(extracted, { recursive: true, force: true });
  await extractNatives(installer, extracted, []);
  const profile = JSON.parse(await fs.readFile(path.join(extracted, "install_profile.json"), "utf8")) as InstallProfile;

  if (profile.processors) {
    // Forge 1.13+: o instalador faz o trabalho pesado (processadores) e grava a versão sozinho.
    await runInstaller(opts.javaPath, installer, opts.dataDir, opts.log);
    return findInstalledForgeId(opts.dataDir, opts.minecraftVersion, opts.forgeVersion);
  }
  // Forge antigo (ex.: 1.8.9): não tem processadores. Basta gravar a versão e copiar o jar universal.
  return installLegacyForge(opts.dataDir, extracted, profile, opts.log);
}

/** Campos do install_profile.json que o launcher usa. */
interface InstallProfile {
  install: { target: string; path: string; filePath: string };
  versionInfo: VersionJson;
  processors?: unknown[];
}

async function installLegacyForge(dataDir: string, extracted: string, profile: InstallProfile, log: (line: string) => void): Promise<string> {
  const id = profile.install.target;
  const versionDir = path.join(dataDir, "versions", id);
  await fs.mkdir(versionDir, { recursive: true });
  await fs.writeFile(path.join(versionDir, `${id}.json`), JSON.stringify(profile.versionInfo, null, 2), "utf8");

  const universal = path.join(extracted, profile.install.filePath);
  const dest = path.join(dataDir, "libraries", mavenPath(profile.install.path));
  await fs.mkdir(path.dirname(dest), { recursive: true });
  await fs.copyFile(universal, dest);
  log(`Forge ${id} instalado (versão e jar universal).`);
  return id;
}

export function runInstaller(javaPath: string, installer: string, dataDir: string, log: (line: string) => void): Promise<void> {
  return new Promise((resolve, reject) => {
    const child = spawn(javaPath, ["-jar", installer, "--installClient", dataDir], {
      cwd: dataDir,
      windowsHide: true,
    });
    const timer = setTimeout(() => child.kill(), 15 * 60 * 1000);
    const forward = (chunk: Buffer): void => {
      for (const line of chunk.toString("utf8").split(/\r?\n/)) {
        if (line.trim()) {
          log(line.trim());
        }
      }
    };
    child.stdout.on("data", forward);
    child.stderr.on("data", forward);
    child.on("error", (error) => {
      clearTimeout(timer);
      reject(error);
    });
    child.on("close", (code) => {
      clearTimeout(timer);
      if (code === 0) {
        resolve();
      } else {
        reject(new Error(`O instalador do Forge terminou com código ${code}.`));
      }
    });
  });
}

/** Lê o JSON de uma versão Forge já instalada. */
export async function loadForgeProfile(dataDir: string, forgeVersionId: string): Promise<VersionJson> {
  const file = path.join(dataDir, "versions", forgeVersionId, `${forgeVersionId}.json`);
  return JSON.parse(await fs.readFile(file, "utf8")) as VersionJson;
}
