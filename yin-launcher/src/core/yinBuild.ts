import { promises as fs } from "node:fs";
import path from "node:path";
import { Downloader, type DownloaderOptions } from "./downloader.js";
import type { YinBuild, YinManifest } from "./types.js";
import type { YinClientConnector } from "./yinClient.js";

/**
 * Instala o jar do Yin-Client (e extras, como mods) na pasta mods/ da instância.
 * Remove jars antigos do Yin antes de gravar, para não ficar com duas versões.
 * O download é validado por sha256 antes de ficar com o nome final.
 */
export async function installYinBuild(
  gameDir: string,
  build: YinBuild,
  connector: YinClientConnector,
  manifest: YinManifest,
  options: DownloaderOptions = {},
): Promise<string> {
  const modsDir = path.join(gameDir, "mods");
  await fs.mkdir(modsDir, { recursive: true });
  const jarName = `yinclient-${manifest.version}.jar`;
  const jobs = [
    { url: connector.resolve(build.jar), dest: path.join(modsDir, jarName), sha256: build.sha256 },
    ...(build.extras ?? []).map((extra) => ({
      url: connector.resolve(extra.path),
      dest: path.join(modsDir, path.basename(extra.path)),
      sha256: extra.sha256,
    })),
  ];

  const wanted = new Set(jobs.map((j) => path.basename(j.dest)));
  for (const file of await fs.readdir(modsDir)) {
    if (/^yinclient-.*\.jar$/i.test(file) && !wanted.has(file)) {
      await fs.rm(path.join(modsDir, file), { force: true });
    }
  }
  await new Downloader(options).run("Yin-Client", jobs);
  return path.join(modsDir, jarName);
}
