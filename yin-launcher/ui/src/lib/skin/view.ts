import { drawCosmetics } from "./art";
import { Loadout, SLOTS, defaultLook, toneAt, type Look, type Style } from "./catalog";
import { Recorder } from "./recorder";
import type { Camera, Skin } from "./render";
import { loadSkin } from "./render";
import { api } from "../bridge";

/** A skin de uma conta, já preparada para desenhar. Sem conta ou sem skin, o personagem padrão. */
export async function skinFor(uuid: string): Promise<Skin> {
  const data = await api.accountSkin(uuid || "default").catch(() => null);
  return loadSkin(data?.dataUrl ?? null, data?.slim);
}

/** @param swing quanto o personagem balança ao andar: 0 parado, 1 correndo */
export function dress(look: Look | null, age: number, swing = 0) {
  const recorder = new Recorder();
  if (look) {
    const colors = look.colors.map((color, i) => toneAt(look.effects[i]!, color, look.seconds[i]!, age * 50));
    drawCosmetics(recorder, new Loadout({ ...look, colors }), false, swing, 0, 0, age);
  }
  return recorder.quads;
}

/** Enquadramento da miniatura de cada lugar. */
export function thumbnailCamera(slot: number, item: number): Camera {
  const deg = (v: number) => (v * Math.PI) / 180;
  // Cabeça e rosto aparecem vestidos em uma cabeça; chapéus altos pedem mais espaço.
  if (slot === 2) {
    const tall = [3, 7, 8, 10, 13].includes(item);
    return { yaw: deg(28), pitch: deg(16), centerY: tall ? -9 : item === 1 ? -7 : -6.5, spanY: tall ? 21 : 16, spanX: 15 };
  }
  if (slot === 3) {
    return { yaw: deg(22), pitch: deg(6), centerY: -4, spanY: 11.5, spanX: 11.5 };
  }
  const views = [[8, 19, 13], [1, 30, 40], [0, 0, 0], [0, 0, 0], [6, 17, 17], [7, 36, 30]] as const;
  const [centerY, spanY, spanX] = views[slot]!;
  const front = slot === 4 && (item === 4 || item === 5);
  const yaw = front ? deg(25) : slot === 4 && item === 6 ? deg(115) : slot === 5 ? deg(20) : deg(165);
  return { yaw, pitch: deg(10), centerY, spanY, spanX };
}

export function thumbLook(slot: number, item: number, style: Style, color: string, detail: string): Look {
  return {
    ...defaultLook(),
    items: SLOTS.map((_, i) => (i === slot ? item : 0)),
    colors: SLOTS.map(() => color),
    styles: SLOTS.map(() => style),
    detail,
  };
}
