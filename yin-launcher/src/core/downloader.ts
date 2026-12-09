import { createHash } from "node:crypto";
import { createReadStream, createWriteStream, promises as fs } from "node:fs";
import path from "node:path";
import { Readable } from "node:stream";
import { pipeline } from "node:stream/promises";
import type { ProgressEvent } from "./types.js";

export interface DownloadJob {
  url: string;
  dest: string;
  sha1?: string;
  sha256?: string;
  sha512?: string;
  size?: number;
}

export interface DownloaderOptions {
  concurrency?: number;
  retries?: number;
  timeoutMs?: number;
  fetcher?: typeof fetch;
  onProgress?: (event: ProgressEvent) => void;
}

export class DownloadError extends Error {
  constructor(
    message: string,
    readonly url: string,
  ) {
    super(message);
    this.name = "DownloadError";
  }
}

export async function hashFile(file: string, algorithm: "sha1" | "sha256" | "sha512"): Promise<string> {
  const hash = createHash(algorithm);
  for await (const chunk of createReadStream(file)) {
    hash.update(chunk as Buffer);
  }
  return hash.digest("hex");
}

/** Verdadeiro se `file` existe e bate com os hashes/tamanho de `job`. */
export async function matchesJob(file: string, job: Pick<DownloadJob, "sha1" | "sha256" | "sha512" | "size">): Promise<boolean> {
  let stat;
  try {
    stat = await fs.stat(file);
  } catch {
    return false;
  }
  if (!stat.isFile()) {
    return false;
  }
  if (job.sha512) {
    return (await hashFile(file, "sha512")).toLowerCase() === job.sha512.toLowerCase();
  }
  if (job.sha1) {
    return (await hashFile(file, "sha1")).toLowerCase() === job.sha1.toLowerCase();
  }
  if (job.sha256) {
    return (await hashFile(file, "sha256")).toLowerCase() === job.sha256.toLowerCase();
  }
  return job.size === undefined || stat.size === job.size;
}

/** Verdadeiro se o destino final do job já existe e está válido. */
export function isValid(job: DownloadJob): Promise<boolean> {
  return matchesJob(job.dest, job);
}

/**
 * Baixador concorrente com retry e backoff exponencial. Arquivos já válidos são
 * pulados. Cada download grava em um .part e só é renomeado depois que o hash bate,
 * então um arquivo corrompido nunca fica com o nome final.
 */
export class Downloader {
  private readonly concurrency: number;
  private readonly retries: number;
  private readonly timeoutMs: number;
  private readonly fetcher: typeof fetch;
  private readonly onProgress?: (event: ProgressEvent) => void;

  constructor(options: DownloaderOptions = {}) {
    this.concurrency = Math.max(1, options.concurrency ?? 8);
    this.retries = options.retries ?? 3;
    this.timeoutMs = options.timeoutMs ?? 30_000;
    this.fetcher = options.fetcher ?? fetch;
    this.onProgress = options.onProgress;
  }

  async run(stage: string, jobs: DownloadJob[]): Promise<void> {
    let done = 0;
    const total = jobs.length;
    this.onProgress?.({ stage, done, total });
    let next = 0;
    const errors: DownloadError[] = [];

    const worker = async (): Promise<void> => {
      while (next < jobs.length) {
        const job = jobs[next++]!;
        try {
          await this.fetchOne(job);
        } catch (error) {
          errors.push(error instanceof DownloadError ? error : new DownloadError(String(error), job.url));
        }
        done++;
        this.onProgress?.({ stage, done, total });
      }
    };

    await Promise.all(Array.from({ length: Math.min(this.concurrency, jobs.length) }, () => worker()));
    if (errors.length > 0) {
      throw new DownloadError(`${errors.length} arquivo(s) falharam em "${stage}". Primeiro: ${errors[0]!.message}`, errors[0]!.url);
    }
  }

  private async fetchOne(job: DownloadJob): Promise<void> {
    if (await isValid(job)) {
      return;
    }
    let lastError: unknown;
    for (let attempt = 0; attempt <= this.retries; attempt++) {
      if (attempt > 0) {
        await new Promise((r) => setTimeout(r, 500 * 2 ** (attempt - 1)));
      }
      try {
        await this.attempt(job);
        return;
      } catch (error) {
        lastError = error;
      }
    }
    throw new DownloadError(`${job.url}: ${(lastError as Error).message}`, job.url);
  }

  private async attempt(job: DownloadJob): Promise<void> {
    await fs.mkdir(path.dirname(job.dest), { recursive: true });
    const part = `${job.dest}.part`;
    const controller = new AbortController();
    const timer = setTimeout(() => controller.abort(), this.timeoutMs);
    try {
      const res = await this.fetcher(job.url, { signal: controller.signal });
      if (!res.ok || !res.body) {
        throw new Error(`HTTP ${res.status}`);
      }
      await pipeline(Readable.fromWeb(res.body as never), createWriteStream(part));
      if (!(await matchesJob(part, job))) {
        await fs.rm(part, { force: true });
        throw new Error("hash ou tamanho não confere");
      }
      await fs.rename(part, job.dest);
    } finally {
      clearTimeout(timer);
    }
  }
}
