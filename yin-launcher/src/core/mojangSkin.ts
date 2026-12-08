import { promises as fs } from "node:fs";
import path from "node:path";

/** Skin pública de uma conta original, direto dos serviços da Mojang. */
export async function fetchMojangSkin(uuid: string): Promise<{ dataUrl: string; slim: boolean } | null> {
  const id = uuid.replace(/-/g, "").toLowerCase();
  if (!/^[0-9a-f]{32}$/.test(id)) return null;
  const profile = await fetch(`https://sessionserver.mojang.com/session/minecraft/profile/${id}`, {
    signal: AbortSignal.timeout(8000),
  });
  if (!profile.ok || profile.status === 204) return null;
  const body = (await profile.json()) as { properties?: Array<{ name: string; value: string }> };
  const textures = body.properties?.find((p) => p.name === "textures");
  if (!textures) return null;
  const decoded = JSON.parse(Buffer.from(textures.value, "base64").toString("utf8")) as {
    textures?: { SKIN?: { url: string; metadata?: { model?: string } } };
  };
  const skin = decoded.textures?.SKIN;
  if (!skin) return null;
  const url = new URL(skin.url);
  if (url.hostname !== "textures.minecraft.net") return null;
  url.protocol = "https:";
  const image = await fetch(url, { signal: AbortSignal.timeout(8000) });
  if (!image.ok) return null;
  const data = Buffer.from(await image.arrayBuffer());
  if (data.length > 128 * 1024) return null;
  return { dataUrl: `data:image/png;base64,${data.toString("base64")}`, slim: skin.metadata?.model === "slim" };
}

/** Perfis oficiais da Mojang com as skins padrão do jogo. */
const DEFAULTS = {
  steve: "c06f89064c8a49119c29ea1dbd1aab82",
  alex: "6ab4317889fd490597f60f67d9d76fd9",
};

/** Mesma regra do jogo para quem não tem skin: o UUID decide entre Steve e Alex. */
export function defaultSkinName(uuid: string): keyof typeof DEFAULTS {
  const id = uuid.replace(/-/g, "");
  if (!/^[0-9a-f]{32}$/i.test(id)) return "steve";
  const mixed = BigInt(`0x${id.slice(0, 16)}`) ^ BigInt(`0x${id.slice(16)}`);
  return ((mixed >> 32n) ^ mixed) & 1n ? "alex" : "steve";
}

/**
 * A skin padrão que a conta veria no jogo. É baixada da própria Mojang (nada dela vai no
 * launcher) e fica guardada para as próximas vezes, inclusive sem internet.
 */
export async function defaultSkin(dataDir: string, uuid: string): Promise<{ dataUrl: string; slim: boolean } | null> {
  const name = defaultSkinName(uuid);
  const file = path.join(dataDir, "cache", `${name}.json`);
  try {
    return JSON.parse(await fs.readFile(file, "utf8")) as { dataUrl: string; slim: boolean };
  } catch {
    // Ainda não guardada.
  }
  const skin = await fetchMojangSkin(DEFAULTS[name]).catch(() => null);
  if (skin) {
    await fs.mkdir(path.dirname(file), { recursive: true });
    await fs.writeFile(file, JSON.stringify(skin), "utf8");
  }
  return skin;
}
