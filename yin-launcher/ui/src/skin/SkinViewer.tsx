import { useEffect, useRef, useState } from "react";
import { drawCosmetics } from "./art";
import { Loadout, SLOTS, type Look } from "./catalog";
import { Recorder } from "./recorder";
import { drawScene, loadSkin, type Camera, type Skin } from "./render";
import { api } from "../bridge";

/** A skin de uma conta, já preparada para desenhar. Sem conta ou sem skin, o personagem padrão. */
export function useSkin(uuid: string, revision = 0): Skin | null {
  const [skin, setSkin] = useState<Skin | null>(null);
  useEffect(() => {
    let cancelled = false;
    const found = uuid ? api.accountSkin(uuid).catch(() => null) : Promise.resolve(null);
    void found.then((data) => loadSkin(data?.dataUrl ?? null, data?.slim)).then((ready) => {
      if (!cancelled) setSkin(ready);
    });
    return () => { cancelled = true; };
  }, [uuid, revision]);
  return skin;
}

function dress(look: Look | null, age: number) {
  const recorder = new Recorder();
  if (look) drawCosmetics(recorder, new Loadout(look), false, 0, 0, 0, age);
  return recorder.quads;
}

/** Personagem que gira arrastando o mouse (ou com as setas do teclado). */
export function SkinViewer({ skin, look = null, back = false, label = "Prévia da skin" }: {
  skin: Skin | null;
  look?: Look | null;
  /** Começa de costas, onde ficam capas e asas. */
  back?: boolean;
  label?: string;
}) {
  const canvas = useRef<HTMLCanvasElement>(null);
  const view = useRef({ yaw: back ? Math.PI - 0.5 : 0.45, pitch: 0.08, held: false, touched: false });
  const props = useRef({ skin, look });
  const dirty = useRef(true);
  props.current = { skin, look };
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
      const { skin: current, look: worn } = props.current;
      if (!current) return;
      const still = document.documentElement.dataset.motion === "reduced";
      const turning = !still && !view.current.held && !view.current.touched;
      const moving = !still && (turning || (worn?.items.some(Boolean) ?? false));
      if (!moving && !dirty.current) return;
      if (turning && now - last < 200) view.current.yaw += (now - last) * 0.0005;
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
      drawScene(target, current, dress(worn, still ? 0 : now / 50), camera);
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
      aria-label={`${label}. Arraste ou use as setas para girar.`}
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
  const views = [[8, 19, 13], [1, 30, 40], [-10, 15, 15], [-4, 9, 11], [6, 17, 17], [7, 36, 30]] as const;
  const [centerY, spanY, spanX] = views[slot]!;
  const front = slot === 2 || slot === 3 || (slot === 4 && (item === 4 || item === 5));
  const yaw = front ? deg(25) : slot === 4 && item === 6 ? deg(115) : slot === 5 ? deg(20) : deg(165);
  return { yaw, pitch: deg(10), centerY, spanY, spanX };
}

export function CosmeticThumb({ slot, item, color, detail }: { slot: number; item: number; color: string; detail: string }) {
  const canvas = useRef<HTMLCanvasElement>(null);
  useEffect(() => {
    const target = canvas.current!;
    target.width = target.height = 112;
    const look: Look = {
      items: SLOTS.map((_, i) => (i === slot ? item : 0)),
      colors: SLOTS.map(() => color),
      detail,
      adjust: SLOTS.map((s) => s.adjust.initial),
    };
    drawScene(target, null, dress(look, 20), thumbnailCamera(slot, item));
  }, [slot, item, color, detail]);
  return <canvas ref={canvas} className="thumb" aria-hidden />;
}
