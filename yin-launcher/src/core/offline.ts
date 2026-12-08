import { createHash } from "node:crypto";
import type { OfflineAccount } from "./types.js";

const USERNAME_RE = /^[A-Za-z0-9_]{3,16}$/;

/** Valida um nick offline pelas regras do Minecraft (3 a 16 caracteres, letras, números e _). */
export function validateOfflineUsername(username: string): string | null {
  if (!USERNAME_RE.test(username)) {
    return "O nome deve ter de 3 a 16 caracteres: letras, números ou _.";
  }
  return null;
}

/**
 * UUID offline determinístico: MD5 de "OfflinePlayer:<nick>", com a versão 3
 * e a variante RFC 4122 aplicadas, no formato com hífens.
 */
export function offlineUuid(username: string): string {
  const bytes = createHash("md5").update(`OfflinePlayer:${username}`, "utf8").digest();
  bytes[6] = (bytes[6]! & 0x0f) | 0x30;
  bytes[8] = (bytes[8]! & 0x3f) | 0x80;
  const hex = bytes.toString("hex");
  return `${hex.slice(0, 8)}-${hex.slice(8, 12)}-${hex.slice(12, 16)}-${hex.slice(16, 20)}-${hex.slice(20)}`;
}

/** Cria uma conta offline já validada. Lança erro se o nick for inválido. */
export function createOfflineAccount(username: string): OfflineAccount {
  const error = validateOfflineUsername(username);
  if (error) {
    throw new Error(error);
  }
  return { kind: "offline", username, uuid: offlineUuid(username) };
}
