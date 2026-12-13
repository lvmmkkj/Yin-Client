import { execFile } from "node:child_process";
import { promises as fs } from "node:fs";
import path from "node:path";
import type { JavaRuntime } from "./types.js";
import { Downloader } from "./downloader.js";
import { extractNatives } from "./zip.js";

const EXE = process.platform === "win32" ? "java.exe" : "java";

/**
 * Java recomendado por faixa de versão, usado quando o JSON da versão não traz
 * `javaVersion` (o valor oficial do Mojang sempre tem prioridade).
 */
export function requiredJavaMajor(minecraftVersion: string): number {
<<<<<<< HEAD
=======
  const snap = /^(\d{2})w\d{2}[a-z]$/i.exec(minecraftVersion.trim());
  if (snap) {
    const year = Number.parseInt(snap[1]!, 10);
    if (year >= 26) return 25;
    if (year >= 24) return 21;
    if (year >= 22) return 17;
    if (year >= 20) return 16;
    return 8;
  }
>>>>>>> 1f79848 (Novas versões adicionadas ao launcher)
  const [, minor = 0, patch = 0] = minecraftVersion.split(".").map((n) => Number.parseInt(n, 10));
  // Numeração nova do Minecraft (26.1 em diante) pede Java 25.
  if (Number.parseInt(minecraftVersion, 10) >= 26) {
    return 25;
  }
  if (minor >= 21) {
    return 21;
  }
  if (minor === 20 && patch >= 5) {
    return 21;
  }
  if (minor >= 18) {
    return 17;
  }
  if (minor === 17) {
    return 16;
  }
  return 8;
}

/** Lê a versão maior a partir da saída de `java -version` (ex.: 1.8.0_402 → 8, 17.0.2 → 17). */
export function parseJavaMajor(output: string): number | null {
  const match = /version "(\d+)(?:\.(\d+))?/.exec(output);
  if (!match) {
    return null;
  }
  const first = Number.parseInt(match[1]!, 10);
  return first === 1 ? Number.parseInt(match[2] ?? "0", 10) : first;
}

function probe(javaPath: string): Promise<JavaRuntime | null> {
  return new Promise((resolve) => {
    execFile(javaPath, ["-version"], { timeout: 8000 }, (error, stdout, stderr) => {
      if (error && !stderr) {
        resolve(null);
        return;
      }
      const major = parseJavaMajor(`${stdout}\n${stderr}`);
      if (major === null) {
        resolve(null);
        return;
      }
      const vendor = /OpenJDK|Temurin|Zulu|Microsoft|Oracle/i.exec(`${stdout}${stderr}`)?.[0] ?? "Java";
      resolve({ path: javaPath, majorVersion: major, vendor });
    });
  });
}

/** Candidatos: JAVA_HOME, PATH e as pastas padrão de instalação de Java no Windows/macOS/Linux. */
export async function candidateJavaPaths(): Promise<string[]> {
  const found = new Set<string>();
  const add = async (candidate: string): Promise<void> => {
    try {
      const stat = await fs.stat(candidate);
      if (stat.isFile()) {
        found.add(path.resolve(candidate));
      }
    } catch {
      // Caminho inexistente: ignora.
    }
  };
  if (process.env.JAVA_HOME) {
    await add(path.join(process.env.JAVA_HOME, "bin", EXE));
  }
  for (const dir of (process.env.PATH ?? "").split(path.delimiter).filter(Boolean)) {
    await add(path.join(dir, EXE));
  }
  const roots = process.platform === "win32"
    ? [
        path.join(process.env.ProgramFiles ?? "C:\\Program Files", "Java"),
        path.join(process.env.ProgramFiles ?? "C:\\Program Files", "Eclipse Adoptium"),
        path.join(process.env.ProgramFiles ?? "C:\\Program Files", "Microsoft"),
      ]
    : process.platform === "darwin"
      ? ["/Library/Java/JavaVirtualMachines"]
      : ["/usr/lib/jvm"];
  for (const root of roots) {
    let entries: string[] = [];
    try {
      entries = await fs.readdir(root);
    } catch {
      continue;
    }
    for (const entry of entries) {
      await add(path.join(root, entry, "bin", EXE));
      await add(path.join(root, entry, "Contents", "Home", "bin", EXE));
    }
  }
  return [...found];
}

/** Detecta runtimes Java instalados, sem repetir o mesmo binário. */
export async function detectJava(): Promise<JavaRuntime[]> {
  const candidates = await candidateJavaPaths();
  const probed = await Promise.all(candidates.map(probe));
  const seen = new Set<string>();
  const result: JavaRuntime[] = [];
  for (const runtime of probed) {
    if (runtime && !seen.has(runtime.path)) {
      seen.add(runtime.path);
      result.push(runtime);
    }
  }
  return result.sort((a, b) => a.majorVersion - b.majorVersion);
}

/**
 * Escolhe o runtime para a versão exigida. A versão exata sempre vence. Para
 * versões modernas (Java 17+), uma versão mais nova também serve (ex.: 24 para 21).
 * Versões antigas (Java 8) exigem a exata: Forge e LWJGL antigos quebram em Java mais novo.
 */
export function pickJava(runtimes: JavaRuntime[], requiredMajor: number): JavaRuntime | null {
  const exact = runtimes.find((r) => r.majorVersion === requiredMajor);
  if (exact || requiredMajor < 17) {
    return exact ?? null;
  }
  const newer = runtimes.filter((r) => r.majorVersion > requiredMajor);
  return newer.sort((a, b) => a.majorVersion - b.majorVersion)[0] ?? null;
}

/** Procura o executável Java dentro de uma pasta extraída (raiz ou um nível abaixo). */
export async function findJavaIn(dir: string): Promise<string | null> {
  let entries: string[] = [];
  try {
    entries = await fs.readdir(dir);
  } catch {
    return null;
  }
  const direct = path.join(dir, "bin", EXE);
  if (await isFile(direct)) {
    return direct;
  }
  for (const entry of entries) {
    const nested = path.join(dir, entry, "bin", EXE);
    if (await isFile(nested)) {
      return nested;
    }
  }
  return null;
}

async function isFile(p: string): Promise<boolean> {
  try {
    return (await fs.stat(p)).isFile();
  } catch {
    return false;
  }
}

interface AdoptiumAsset {
  binary: { package: { name: string; link: string; checksum: string; size: number } };
}

/** Plataforma no formato da API do Adoptium (Temurin). Só Windows x64 tem extração de zip aqui. */
function adoptiumTarget(): { os: string; arch: string } {
  const os = process.platform === "win32" ? "windows" : process.platform === "darwin" ? "mac" : "linux";
  const arch = process.arch === "arm64" ? "aarch64" : "x64";
  return { os, arch };
}

/**
 * Baixa e instala o Temurin (Adoptium) da versão pedida em `<dataDir>/runtimes/<major>`.
 * O pacote é validado por sha256 pela própria API antes de ser extraído. Só funciona
 * com zip, então hoje é restrito ao Windows; nas outras plataformas lança erro claro.
 */
export async function installJava(
  major: number,
  dataDir: string,
  options: { fetcher?: typeof fetch; onProgress?: (done: number, total: number) => void } = {},
): Promise<string> {
  const fetcher = options.fetcher ?? fetch;
  const runtimeDir = path.join(dataDir, "runtimes", String(major));
  const existing = await findJavaIn(runtimeDir);
  if (existing) {
    return existing;
  }
  const target = adoptiumTarget();
  if (target.os !== "windows") {
    throw new Error(`Instalação automática do Java ${major} ainda não existe para ${target.os}. Instale o Java ${major} e escolha o caminho na instância.`);
  }

  const metaUrl = `https://api.adoptium.net/v3/assets/latest/${major}/hotspot?architecture=${target.arch}&image_type=jdk&os=${target.os}&vendor=eclipse`;
  const metaRes = await fetcher(metaUrl).catch(() => {
    throw new Error("Não foi possível consultar o Adoptium para baixar o Java. Verifique a conexão.");
  });
  if (!metaRes.ok) {
    throw new Error(`O Adoptium não tem o Java ${major} para ${target.os}/${target.arch} (HTTP ${metaRes.status}).`);
  }
  const assets = (await metaRes.json()) as AdoptiumAsset[];
  const pkg = assets[0]?.binary.package;
  if (!pkg) {
    throw new Error(`O Adoptium não devolveu um pacote para o Java ${major}.`);
  }

  const archive = path.join(dataDir, "cache", "downloads", pkg.name);
  await new Downloader({
    fetcher,
    concurrency: 1,
    onProgress: (p) => options.onProgress?.(p.done, p.total),
  }).run("Java", [{ url: pkg.link, dest: archive, sha256: pkg.checksum, size: pkg.size }]);

  await fs.rm(runtimeDir, { recursive: true, force: true });
  await extractNatives(archive, runtimeDir, []);
  const javaPath = await findJavaIn(runtimeDir);
  if (!javaPath) {
    throw new Error(`O pacote do Java ${major} foi extraído, mas o java não foi encontrado.`);
  }
  return javaPath;
}
