import { spawn } from "node:child_process";
import { promises as fs } from "node:fs";
import path from "node:path";
import type { Account, InstanceConfig, LogLine, VersionJson } from "./types.js";
import { extractNatives } from "./zip.js";
import { expandArguments, type ResolvedLibrary } from "./versions.js";

export interface LaunchPlan {
  javaPath: string;
  args: string[];
  workingDir: string;
  nativesDir: string;
}

export interface LaunchInput {
  config: InstanceConfig;
  json: VersionJson;
  clientJar: string;
  libraries: ResolvedLibrary[];
  libRoot: string;
  assetsDir: string;
  /** Pasta com os assets pelo nome (versões antigas). Sem ela, usa `assetsDir`. */
  gameAssetsDir?: string;
  account: Account;
  javaPath: string;
  /** Diretório de natives dentro do cache da versão. */
  nativesDir: string;
  /** Servidor para entrar direto ao abrir o jogo (opcional). */
  server?: { host: string; port: number };
  /** Tamanho da janela do jogo ou tela cheia (opcional). */
  window?: GameWindow;
  /** Argumentos extras do jogo (modo avançado). */
  extraGameArgs?: string[];
}

export interface GameWindow {
  width: number;
  height: number;
  fullscreen: boolean;
}

/** Todas as versões, inclusive a 1.8.9, entendem estes argumentos. */
export function windowArgs(window: GameWindow): string[] {
  return window.fullscreen ? ["--fullscreen"] : ["--width", String(window.width), "--height", String(window.height)];
}

/**
 * Argumentos para entrar direto num servidor. 1.20 em diante usa `--quickPlayMultiplayer`;
 * versões anteriores (inclusive 1.8.9) usam `--server` e `--port`.
 */
export function serverArgs(versionId: string, server: { host: string; port: number }): string[] {
  const match = /^(\d+)\.(\d+)/.exec(versionId);
  const modern = match !== null && (Number(match[1]) > 1 || Number(match[2]) >= 20);
  if (modern) {
    return ["--quickPlayMultiplayer", `${server.host}:${server.port}`];
  }
  return ["--server", server.host, "--port", String(server.port)];
}

/** Monta o classpath com o client.jar no fim, como o launcher oficial. */
export function buildClasspath(libRoot: string, libraries: ResolvedLibrary[], clientJar: string): string {
  const sep = process.platform === "win32" ? ";" : ":";
  const jars = libraries.filter((l) => !l.native).map((l) => path.join(libRoot, l.path));
  return [...jars, clientJar].join(sep);
}

/** Argumentos de linha de comando para o `java`. Suporta o formato novo e o antigo (1.8.9). */
export function buildArgs(input: LaunchInput): string[] {
  const { config, json, account } = input;
  const vars: Record<string, string> = {
    auth_player_name: account.username,
    version_name: json.id,
    game_directory: config.gameDir,
    assets_root: input.assetsDir,
    assets_index_name: json.assetIndex.id,
    auth_uuid: account.uuid,
    auth_access_token: account.kind === "microsoft" ? account.accessToken : "0",
    clientid: "",
    auth_xuid: "",
    user_type: account.kind === "microsoft" ? "msa" : "legacy",
    version_type: json.type,
    natives_directory: input.nativesDir,
    launcher_name: "YinLauncher",
    launcher_version: "0.1.0",
    classpath: buildClasspath(input.libRoot, input.libraries, input.clientJar),
    // Usadas pelos argumentos do Forge 1.13+.
    library_directory: input.libRoot,
    classpath_separator: process.platform === "win32" ? ";" : ":",
    game_assets: input.gameAssetsDir ?? input.assetsDir,
    user_properties: "{}",
    resolution_width: "854",
    resolution_height: "480",
  };
  const fill = (text: string): string => text.replace(/\$\{([a-z_]+)\}/g, (_, key: string) => vars[key] ?? "");

  const memory = [`-Xms${config.minMemoryMb}M`, `-Xmx${config.maxMemoryMb}M`];
  const jvmFromJson = json.arguments
    ? expandArguments(json.arguments.jvm).map(fill)
    : ["-Djava.library.path=${natives_directory}", "-cp", "${classpath}"].map(fill);
  const gameFromJson = json.arguments
    ? expandArguments(json.arguments.game).map(fill)
    : (json.minecraftArguments ?? "").split(" ").filter(Boolean).map(fill);

  const join = input.server ? serverArgs(json.id, input.server) : [];
  const size = input.window ? windowArgs(input.window) : [];
  return [...memory, ...config.jvmArgs, ...jvmFromJson, json.mainClass, ...gameFromJson, ...size, ...join, ...(input.extraGameArgs ?? [])];
}

/** Extrai os natives de cada biblioteca marcada como native. */
export async function prepareNatives(libRoot: string, libraries: ResolvedLibrary[], nativesDir: string): Promise<void> {
  await fs.rm(nativesDir, { recursive: true, force: true });
  await fs.mkdir(nativesDir, { recursive: true });
  for (const lib of libraries.filter((l) => l.native)) {
    await extractNatives(path.join(libRoot, lib.path), nativesDir, lib.exclude);
  }
}

/** Remove segredos (tokens) de uma linha antes de ela ir para o log. */
export function redact(text: string, secrets: string[]): string {
  let out = text;
  for (const secret of secrets) {
    if (secret.length >= 8) {
      out = out.split(secret).join("[REDACTED]");
    }
  }
  return out;
}

export interface RunHandle {
  pid: number | undefined;
  exited: Promise<number>;
  kill(): void;
}

/**
 * Inicia o processo do jogo. stdout e stderr são enviados linha a linha para `onLog`,
 * com tokens substituídos por [REDACTED]. Resolve com o código de saída.
 */
export function runGame(plan: LaunchPlan, secrets: string[], onLog: (line: LogLine) => void): RunHandle {
  const child = spawn(plan.javaPath, plan.args, { cwd: plan.workingDir, windowsHide: false });
  const pipe = (stream: NodeJS.ReadableStream | null, source: LogLine["source"]): void => {
    if (!stream) {
      return;
    }
    let buffer = "";
    stream.setEncoding("utf8");
    stream.on("data", (chunk: string) => {
      buffer += chunk;
      let idx: number;
      while ((idx = buffer.indexOf("\n")) >= 0) {
        const line = buffer.slice(0, idx).replace(/\r$/, "");
        buffer = buffer.slice(idx + 1);
        onLog({ source, text: redact(line, secrets), at: Date.now() });
      }
    });
    stream.on("end", () => {
      if (buffer) {
        onLog({ source, text: redact(buffer, secrets), at: Date.now() });
      }
    });
  };
  pipe(child.stdout, "game-out");
  pipe(child.stderr, "game-err");
  const exited = new Promise<number>((resolve) => {
    child.on("error", (error) => {
      onLog({ source: "launcher", text: redact(`Falha ao iniciar o Java: ${error.message}`, secrets), at: Date.now() });
      resolve(-1);
    });
    child.on("close", (code) => resolve(code ?? -1));
  });
  return { pid: child.pid, exited, kill: () => child.kill() };
}
