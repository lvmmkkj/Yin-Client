import { promises as fs } from "node:fs";
import path from "node:path";
import { Downloader, type DownloaderOptions } from "./downloader.js";
import { modPrefix } from "./modrinth.js";
import type { YinBuild } from "./types.js";

const CLIENT_JAR = /^yinclient-.*\.jar$/i;

/** Nome do arquivo no fim de um endereço, já sem os `%2B` e afins. */
function fileName(url: string): string {
  return path.basename(decodeURIComponent(new URL(url).pathname));
}

/** Tira o Yin-Client da pasta mods/ da instância. Os outros mods ficam como estão. */
export async function removeYinBuild(gameDir: string, keep: string = ""): Promise<void> {
  const modsDir = path.join(gameDir, "mods");
  for (const file of await fs.readdir(modsDir).catch(() => [] as string[])) {
    if (CLIENT_JAR.test(file) && file !== keep) {
      await fs.rm(path.join(modsDir, file), { force: true });
    }
  }
}

/**
 * Instala o jar do Yin-Client na pasta mods/ da instância, com os extras (Fabric API).
 * Um extra é pulado se a pasta já tem aquele mod em outra versão. O jar antigo do
 * client só sai depois que o novo baixou e a soma sha256 conferiu.
 */
export async function installYinBuild(gameDir: string, build: YinBuild, options: DownloaderOptions = {}): Promise<string> {
  const modsDir = path.join(gameDir, "mods");
  await fs.mkdir(modsDir, { recursive: true });
  const present = (await fs.readdir(modsDir)).map((f) => f.toLowerCase());
  const jarName = fileName(build.jar);
  const extras = (build.extras ?? []).filter((extra) => {
    const name = fileName(extra.path);
    const prefix = modPrefix(name);
    return prefix === "" || !present.some((f) => modPrefix(f) === prefix && f.endsWith(".jar") && f !== name.toLowerCase());
  });
  await new Downloader(options).run("Yin-Client", [
    { url: build.jar, dest: path.join(modsDir, jarName), sha256: build.sha256 },
    ...extras.map((extra) => ({ url: extra.path, dest: path.join(modsDir, fileName(extra.path)), sha256: extra.sha256 })),
  ]);
  await removeYinBuild(gameDir, jarName);
  return path.join(modsDir, jarName);
}
