import { execFile } from "node:child_process";
import { promises as fs } from "node:fs";
import path from "node:path";
import type { JavaRuntime } from "./types.js";

const EXE = process.platform === "win32" ? "java.exe" : "java";

/**
 * Java recomendado por faixa de versão, usado quando o JSON da versão não traz
 * `javaVersion` (o valor oficial do Mojang sempre tem prioridade).
 */
export function requiredJavaMajor(minecraftVersion: string): number {
  const [, minor = 0, patch = 0] = minecraftVersion.split(".").map((n) => Number.parseInt(n, 10));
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

/** Escolhe o primeiro runtime cuja versão maior é exatamente a exigida (Minecraft não roda bem em outra). */
export function pickJava(runtimes: JavaRuntime[], requiredMajor: number): JavaRuntime | null {
  const exact = runtimes.find((r) => r.majorVersion === requiredMajor);
  if (exact) {
    return exact;
  }
  // Versões mais novas do Java costumam rodar jogos que pedem uma anterior (ex.: 24 para 21).
  // A menor versão que atende ao mínimo é a escolha.
  const newer = runtimes.filter((r) => r.majorVersion > requiredMajor);
  return newer.sort((a, b) => a.majorVersion - b.majorVersion)[0] ?? null;
}
