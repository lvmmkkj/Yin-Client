import { mkdir, readFile, rename, rm, writeFile } from "node:fs/promises";
import path from "node:path";

/** Tamanho máximo de um PNG de skin. As skins oficiais têm poucos KB. */
export const MAX_SKIN_BYTES = 64 * 1024;

const PNG_SIGNATURE = Buffer.from([0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a]);
const UUID_RE = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;

/**
 * Valida um PNG de skin: assinatura PNG, dimensões 64x64 (ou 64x32, formato antigo),
 * 8 bits por canal e cor RGB, paleta ou RGBA. Devolve o erro em português ou null.
 */
export function validateSkinPng(data: Buffer): string | null {
  if (data.length < 33 || data.length > MAX_SKIN_BYTES) {
    return "A skin deve ser um PNG de até 64 KB.";
  }
  if (!data.subarray(0, 8).equals(PNG_SIGNATURE)) {
    return "O arquivo não é um PNG válido.";
  }
  // IHDR é sempre o primeiro bloco: largura em 16..19, altura em 20..23, bits em 24, cor em 25.
  if (data.toString("ascii", 12, 16) !== "IHDR") {
    return "O PNG não tem cabeçalho IHDR válido.";
  }
  const width = data.readUInt32BE(16);
  const height = data.readUInt32BE(20);
  const bitDepth = data[24];
  const colorType = data[25];
  if (width !== 64 || (height !== 64 && height !== 32)) {
    return "A skin deve ter 64x64 pixels (ou 64x32, formato antigo).";
  }
  if (bitDepth !== 8 || ![2, 3, 6].includes(colorType ?? -1)) {
    return "A skin deve ser PNG de 8 bits por canal (RGB, paleta ou RGBA).";
  }
  return null;
}

/** Caminho do arquivo de skin de uma conta. O UUID é validado para não sair da pasta. */
export function skinPath(dataDir: string, uuid: string): string {
  if (!UUID_RE.test(uuid)) {
    throw new Error("UUID de conta inválido.");
  }
  return path.join(dataDir, "skins", `${uuid.toLowerCase()}.png`);
}

export async function writeSkin(dataDir: string, uuid: string, data: Buffer): Promise<void> {
  const file = skinPath(dataDir, uuid);
  await mkdir(path.dirname(file), { recursive: true });
  // Grava em arquivo temporário e troca no fim: uma queda no meio não deixa skin corrompida.
  const temp = `${file}.tmp`;
  await writeFile(temp, data);
  await rename(temp, file);
}

/** Lê a skin da conta, ou null se ela não tiver skin. */
export async function readSkin(dataDir: string, uuid: string): Promise<Buffer | null> {
  try {
    return await readFile(skinPath(dataDir, uuid));
  } catch (error) {
    if ((error as NodeJS.ErrnoException).code === "ENOENT") {
      return null;
    }
    throw error;
  }
}

export async function removeSkin(dataDir: string, uuid: string): Promise<void> {
  await rm(skinPath(dataDir, uuid), { force: true });
}

/** Acompanha a troca de nick: o UUID muda, então a skin vai para o arquivo do novo UUID. */
export async function moveSkin(dataDir: string, fromUuid: string, toUuid: string): Promise<void> {
  if (fromUuid.toLowerCase() === toUuid.toLowerCase()) {
    return; // Mesmo nick, mesmo UUID: remover aqui apagaria a skin.
  }
  const data = await readSkin(dataDir, fromUuid);
  if (!data) {
    return;
  }
  await writeSkin(dataDir, toUuid, data);
  await removeSkin(dataDir, fromUuid);
}
