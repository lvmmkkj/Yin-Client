import { promises as fs } from "node:fs";
import path from "node:path";
import { inflateRawSync } from "node:zlib";

interface ZipEntry {
  name: string;
  method: number;
  compressedSize: number;
  localHeaderOffset: number;
}

const EOCD_SIG = 0x06054b50;
const CEN_SIG = 0x02014b50;
const LOC_SIG = 0x04034b50;

/** Lê o diretório central de um ZIP/JAR em memória. */
export function readCentralDirectory(buf: Buffer): ZipEntry[] {
  let eocd = -1;
  const minOffset = Math.max(0, buf.length - 22 - 0xffff);
  for (let i = buf.length - 22; i >= minOffset; i--) {
    if (buf.readUInt32LE(i) === EOCD_SIG) {
      eocd = i;
      break;
    }
  }
  if (eocd < 0) {
    throw new Error("Arquivo ZIP inválido: fim do diretório central não encontrado.");
  }
  const count = buf.readUInt16LE(eocd + 10);
  let offset = buf.readUInt32LE(eocd + 16);
  const entries: ZipEntry[] = [];
  for (let n = 0; n < count; n++) {
    if (buf.readUInt32LE(offset) !== CEN_SIG) {
      throw new Error("Arquivo ZIP inválido: entrada do diretório central corrompida.");
    }
    const method = buf.readUInt16LE(offset + 10);
    const compressedSize = buf.readUInt32LE(offset + 20);
    const nameLen = buf.readUInt16LE(offset + 28);
    const extraLen = buf.readUInt16LE(offset + 30);
    const commentLen = buf.readUInt16LE(offset + 32);
    const localHeaderOffset = buf.readUInt32LE(offset + 42);
    const name = buf.toString("utf8", offset + 46, offset + 46 + nameLen);
    entries.push({ name, method, compressedSize, localHeaderOffset });
    offset += 46 + nameLen + extraLen + commentLen;
  }
  return entries;
}

/** Garante que `name` fica dentro de `destRoot` (sem `..`, sem caminho absoluto). */
export function safeTarget(destRoot: string, name: string): string {
  const normalized = name.replace(/\\/g, "/");
  if (normalized.startsWith("/") || /^[a-zA-Z]:/.test(normalized)) {
    throw new Error(`Caminho absoluto recusado no ZIP: ${name}`);
  }
  const root = path.resolve(destRoot);
  const target = path.resolve(root, normalized);
  if (target !== root && !target.startsWith(root + path.sep)) {
    throw new Error(`Caminho fora da pasta de destino recusado no ZIP: ${name}`);
  }
  return target;
}

/**
 * Extrai um JAR de natives para `destDir`, pulando entradas que começam com
 * algum prefixo de `exclude` (ex.: "META-INF/"). Retorna quantos arquivos foram gravados.
 */
export async function extractNatives(jarPath: string, destDir: string, exclude: string[] = []): Promise<number> {
  const buf = await fs.readFile(jarPath);
  const entries = readCentralDirectory(buf);
  await fs.mkdir(destDir, { recursive: true });
  let written = 0;
  for (const entry of entries) {
    if (entry.name.endsWith("/")) {
      continue;
    }
    if (exclude.some((prefix) => entry.name.startsWith(prefix))) {
      continue;
    }
    const target = safeTarget(destDir, entry.name);
    const data = readEntry(buf, entry);
    await fs.mkdir(path.dirname(target), { recursive: true });
    await fs.writeFile(target, data);
    written++;
  }
  return written;
}

function readEntry(buf: Buffer, entry: ZipEntry): Buffer {
  const loc = entry.localHeaderOffset;
  if (buf.readUInt32LE(loc) !== LOC_SIG) {
    throw new Error(`Cabeçalho local inválido para ${entry.name}`);
  }
  const nameLen = buf.readUInt16LE(loc + 26);
  const extraLen = buf.readUInt16LE(loc + 28);
  const start = loc + 30 + nameLen + extraLen;
  const raw = buf.subarray(start, start + entry.compressedSize);
  if (entry.method === 0) {
    return Buffer.from(raw);
  }
  if (entry.method === 8) {
    return inflateRawSync(raw);
  }
  throw new Error(`Método de compressão não suportado (${entry.method}) em ${entry.name}`);
}
