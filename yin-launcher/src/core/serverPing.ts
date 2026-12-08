import { resolveSrv } from "node:dns/promises";
import { connect } from "node:net";

/** Consulta o que a lista de servidores do jogo mostra: ícone e jogadores. */
export interface ServerStatus {
  favicon: string | null;
  online: number;
  max: number;
}

const FAVICON_RE = /^data:image\/png;base64,[A-Za-z0-9+/=]+$/;
const MAX_REPLY = 512 * 1024;
const MAX_FAVICON = 200 * 1024;

export function varInt(value: number): Buffer {
  const out: number[] = [];
  let rest = value >>> 0;
  do {
    const byte = rest & 0x7f;
    rest >>>= 7;
    out.push(rest ? byte | 0x80 : byte);
  } while (rest);
  return Buffer.from(out);
}

/** Devolve o valor e onde ele termina, ou null se ainda não chegou inteiro. */
function readVarInt(data: Buffer, at: number): [number, number] | null {
  let value = 0;
  for (let i = 0; i < 5; i++) {
    if (at + i >= data.length) return null;
    const byte = data[at + i]!;
    value |= (byte & 0x7f) << (7 * i);
    if (!(byte & 0x80)) return [value >>> 0, at + i + 1];
  }
  throw new Error("Resposta inválida do servidor.");
}

function packet(...parts: Buffer[]): Buffer {
  const body = Buffer.concat(parts);
  return Buffer.concat([varInt(body.length), body]);
}

export function parseStatus(text: string): ServerStatus {
  const json = JSON.parse(text) as { favicon?: unknown; players?: { online?: unknown; max?: unknown } };
  const icon = typeof json.favicon === "string" ? json.favicon.replace(/\n/g, "") : "";
  const count = (value: unknown) => (typeof value === "number" && Number.isFinite(value) ? Math.max(0, Math.round(value)) : 0);
  return {
    favicon: icon.length <= MAX_FAVICON && FAVICON_RE.test(icon) ? icon : null,
    online: count(json.players?.online),
    max: count(json.players?.max),
  };
}

export async function pingServer(host: string, port: number, timeoutMs = 5000): Promise<ServerStatus> {
  // Muitos servidores publicam o endereço real em um registro SRV.
  let target = { host, port };
  if (port === 25565) {
    const records = await resolveSrv(`_minecraft._tcp.${host}`).catch(() => []);
    if (records[0]) target = { host: records[0].name, port: records[0].port };
  }
  return new Promise((resolve, reject) => {
    const socket = connect(target.port, target.host);
    let data = Buffer.alloc(0);
    const timer = setTimeout(() => finish(new Error("O servidor não respondeu.")), timeoutMs);
    function finish(error: Error | null, status?: ServerStatus): void {
      clearTimeout(timer);
      socket.destroy();
      if (status) resolve(status);
      else reject(error ?? new Error("Resposta inválida do servidor."));
    }
    socket.on("error", (error) => finish(error));
    socket.on("close", () => finish(new Error("O servidor encerrou a conexão.")));
    socket.on("connect", () => {
      const name = Buffer.from(target.host, "utf8");
      const portBytes = Buffer.alloc(2);
      portBytes.writeUInt16BE(target.port);
      // Aperto de mão pedindo o estado (próximo passo 1), seguido do pedido em si.
      socket.write(packet(varInt(0), varInt(47), varInt(name.length), name, portBytes, varInt(1)));
      socket.write(packet(varInt(0)));
    });
    socket.on("data", (chunk) => {
      data = Buffer.concat([data, chunk]);
      if (data.length > MAX_REPLY) return finish(new Error("Resposta grande demais."));
      try {
        const length = readVarInt(data, 0);
        if (!length || data.length < length[1] + length[0]) return;
        const id = readVarInt(data, length[1])!;
        const size = readVarInt(data, id[1])!;
        finish(null, parseStatus(data.subarray(size[1], size[1] + size[0]).toString("utf8")));
      } catch (error) {
        finish(error as Error);
      }
    });
  });
}
