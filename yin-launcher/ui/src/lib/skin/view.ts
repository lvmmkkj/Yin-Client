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

/** Ângulo da miniatura de cada lugar; o enquadramento é calculado pelo que for desenhado. */
export function thumbnailCamera(slot: number, item: number): Camera {
  const deg = (v: number) => (v * Math.PI) / 180;
  // Cabeça e rosto quase de frente; asas bem de costas, para os dois lados ficarem iguais.
  const [yaw, pitch] = slot === 2 ? [20, 12] : slot === 3 ? [12, 4]
    : slot === 4 ? [item === 4 || item === 5 ? 25 : item === 6 ? 115 : 165, 10]
    : slot === 5 ? [20, 10] : slot === 1 ? [180, 6] : [165, 10];
  return { yaw: deg(yaw), pitch: deg(pitch), centerY: 0, spanY: 1, spanX: 1, fit: true };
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
