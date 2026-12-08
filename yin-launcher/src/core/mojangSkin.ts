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
