/** Servidor favorito: nome amigável e endereço já validado. */
export interface ServerAddress {
  host: string;
  port: number;
}

const HOST_RE = /^(?=.{1,253}$)([A-Za-z0-9]([A-Za-z0-9-]{0,61}[A-Za-z0-9])?)(\.[A-Za-z0-9]([A-Za-z0-9-]{0,61}[A-Za-z0-9])?)*$/;

/**
 * Lê "host" ou "host:porta" (porta padrão 25565). Aceita nomes de domínio e IPv4.
 * Lança erro com mensagem em português quando o endereço é inválido.
 */
export function parseServerAddress(input: string): ServerAddress {
  const text = input.trim();
  const colon = text.lastIndexOf(":");
  const hostPart = colon >= 0 ? text.slice(0, colon) : text;
  const portPart = colon >= 0 ? text.slice(colon + 1) : "";

  if (!HOST_RE.test(hostPart)) {
    throw new Error("Endereço inválido. Use um domínio ou IP, como jogar.exemplo.com ou 192.168.0.10.");
  }
  if (portPart === "") {
    return { host: hostPart, port: 25565 };
  }
  if (!/^\d{1,5}$/.test(portPart)) {
    throw new Error("A porta precisa ser um número entre 1 e 65535.");
  }
  const port = Number(portPart);
  if (port < 1 || port > 65535) {
    throw new Error("A porta precisa ser um número entre 1 e 65535.");
  }
  return { host: hostPart, port };
}
