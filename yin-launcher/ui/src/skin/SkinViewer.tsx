import { useEffect, useRef, useState } from "react";
import { drawCosmetics } from "./art";
import { defaultLook, Loadout, SLOTS, toneAt, type Look, type Style } from "./catalog";
import { Recorder } from "./recorder";
import { drawScene, loadSkin, type Camera, type Skin } from "./render";
import { api } from "../bridge";

/** A skin de uma conta, já preparada para desenhar. Sem conta ou sem skin, o personagem padrão. */
export function useSkin(uuid: string, revision = 0): Skin | null {
  const [skin, setSkin] = useState<Skin | null>(null);
  useEffect(() => {
    let cancelled = false;
    const found = api.accountSkin(uuid || "default").catch(() => null);
    void found.then((data) => loadSkin(data?.dataUrl ?? null, data?.slim)).then((ready) => {
      if (!cancelled) setSkin(ready);
    });
    return () => { cancelled = true; };
  }, [uuid, revision]);
  return skin;
}

/** @param swing quanto o personagem balança ao andar: 0 parado, 1 correndo */
function dress(look: Look | null, age: number, swing = 0) {
  const recorder = new Recorder();
  if (look) {
    const colors = look.colors.map((color, i) => toneAt(look.effects[i]!, color, look.seconds[i]!, age * 50));
    drawCosmetics(recorder, new Loadout({ ...look, colors }), false, swing, 0, 0, age);
  }
  return recorder.quads;
}

/** Personagem que gira arrastando o mouse (ou com as setas do teclado). */
export function SkinViewer({ skin, look = null, back = false, label = "Prévia da skin", swing = 0 }: {
  skin: Skin | null;
  look?: Look | null;
  /** Começa de costas, onde ficam capas e asas. */
  back?: boolean;
  label?: string;
  swing?: number;
}) {
  const canvas = useRef<HTMLCanvasElement>(null);
  const view = useRef({ yaw: back ? Math.PI - 0.5 : 0.45, pitch: 0.08, held: false, touched: false });
  const props = useRef({ skin, look, swing });
  const dirty = useRef(true);
  props.current = { skin, look, swing };
  dirty.current = true;

  useEffect(() => {
    view.current.yaw = back ? Math.PI - 0.5 : 0.45;
    view.current.touched = back;
    dirty.current = true;
  }, [back]);

  useEffect(() => {
    const target = canvas.current!;
    let frame = 0;
    let last = 0;
    let visible = true;
    const observer = new IntersectionObserver((entries) => { visible = entries[0]?.isIntersecting ?? true; });
    observer.observe(target);
    const resize = new ResizeObserver(() => { dirty.current = true; });
    resize.observe(target);
    const loop = (now: number) => {
      frame = requestAnimationFrame(loop);
      // 30 quadros bastam; parado, escondido ou fora da tela, não desenha.
      if (now - last < 32 || !visible || document.hidden) return;
      const { skin: current, look: worn, swing: walking } = props.current;
      if (!current) return;
      const still = document.documentElement.dataset.motion === "reduced";
      const turning = !still && !view.current.held && !view.current.touched;
      const moving = !still && (turning || walking > 0 || (worn?.items.some(Boolean) ?? false));
      if (!moving && !dirty.current) return;
      if (turning) view.current.yaw = 0.35 + Math.sin(now / 1600) * 0.45;
      last = now;
      dirty.current = false;
      const ratio = Math.min(2, window.devicePixelRatio || 1);
      const width = Math.round(target.clientWidth * ratio);
      const height = Math.round(target.clientHeight * ratio);
      if (target.width !== width || target.height !== height) {
        target.width = width;
        target.height = height;
      }
      const camera: Camera = {
        yaw: view.current.yaw,
        pitch: view.current.pitch,
        centerY: worn?.items[2] ? 5 : 8,
        spanY: worn?.items[2] ? 44 : 37,
        spanX: worn?.items[1] ? 46 : worn?.items[5] ? 32 : 20,
      };
      // Os membros balançam junto com os cosméticos: mais rápido e mais largo correndo.
      const ticks = still ? 0 : now / 50;
      const pose = { phase: ticks * 0.6662 * (0.45 + 0.35 * walking), amount: still ? 0 : walking * 0.75 };
      drawScene(target, current, dress(worn, ticks, walking), camera, false, pose);
    };
    frame = requestAnimationFrame(loop);
    return () => {
      cancelAnimationFrame(frame);
      observer.disconnect();
      resize.disconnect();
    };
  }, []);

  function turn(dx: number, dy: number): void {
    view.current.yaw += dx * 0.012;
    view.current.pitch = Math.max(-0.5, Math.min(0.6, view.current.pitch + dy * 0.006));
    view.current.touched = true;
    dirty.current = true;
  }

  return (
    <canvas
      ref={canvas}
      className="skin-viewer"
      role="img"
      aria-label={label}
      tabIndex={0}
      onPointerDown={(e) => { view.current.held = true; e.currentTarget.setPointerCapture(e.pointerId); }}
      onPointerUp={() => { view.current.held = false; }}
      onPointerCancel={() => { view.current.held = false; }}
      onPointerMove={(e) => { if (view.current.held) turn(e.movementX, e.movementY); }}
      onKeyDown={(e) => {
        if (e.key === "ArrowLeft") turn(-25, 0);
        if (e.key === "ArrowRight") turn(25, 0);
      }}
    />
  );
}

/** Enquadramento da miniatura de cada lugar. */
function thumbnailCamera(slot: number, item: number): Camera {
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

export function CosmeticThumb({ slot, item, style, color, detail, skin }: {
  slot: number; item: number; style: Style; color: string; detail: string; skin: Skin | null;
}) {
  const canvas = useRef<HTMLCanvasElement>(null);
  useEffect(() => {
    const target = canvas.current!;
    target.width = target.height = 112;
    const look: Look = {
      ...defaultLook(),
      items: SLOTS.map((_, i) => (i === slot ? item : 0)),
      colors: SLOTS.map(() => color),
      styles: SLOTS.map(() => style),
      detail,
    };
    const onHead = slot === 2 || slot === 3;
    drawScene(target, onHead ? skin : null, dress(look, 20), thumbnailCamera(slot, item), onHead);
  }, [slot, item, style, color, detail, skin]);
  return <canvas ref={canvas} className="thumb" aria-hidden />;
}
