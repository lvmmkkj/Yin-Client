import { promises as fs } from "node:fs";

/** Mesma trava do Rust (store_lock.rs): `<arquivo>.lock` com exclusividade, expira em 30 s. */
const STALE_AFTER_MS = 30_000;
const WAIT_UP_TO_MS = 10_000;

/** Pega a trava do arquivo e devolve a função que a solta. */
export async function acquireFileLock(file: string): Promise<() => Promise<void>> {
  const lock = `${file}.lock`;
  const deadline = Date.now() + WAIT_UP_TO_MS;
  for (;;) {
    try {
      await fs.writeFile(lock, "", { flag: "wx" });
      return () => fs.rm(lock, { force: true });
    } catch (error) {
      if ((error as NodeJS.ErrnoException).code !== "EEXIST") throw error;
    }
    const stat = await fs.stat(lock).catch(() => null);
    if (stat && Date.now() - stat.mtimeMs > STALE_AFTER_MS) {
      await fs.rm(lock, { force: true });
      continue;
    }
    if (Date.now() >= deadline) {
      throw new Error("Outro processo está gravando as instâncias. Tente de novo.");
    }
    await new Promise((resolve) => setTimeout(resolve, 25));
  }
}
