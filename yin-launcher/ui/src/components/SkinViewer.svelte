<script lang="ts">
  import type { Look } from "../lib/skin/catalog";
  import { drawScene, type Camera, type Skin } from "../lib/skin/render";
  import { dress } from "../lib/skin/view";

  /** Personagem que gira arrastando o mouse (ou com as setas do teclado). */
  let { skin, look = null, back = false, label = "Prévia da skin", swing = 0 }: {
    skin: Skin | null; look?: Look | null; back?: boolean; label?: string; swing?: number;
  } = $props();

  let canvas: HTMLCanvasElement;
  const view = { yaw: 0.45, pitch: 0.08, held: false, touched: false };
  let dirty = true;

  // Começa de costas quando pedido, onde ficam capas e asas.
  $effect(() => {
    view.yaw = back ? Math.PI - 0.5 : 0.45;
    view.touched = back;
    dirty = true;
  });
  $effect(() => { void skin; void look; void swing; dirty = true; });

  $effect(() => {
    const target = canvas;
    let frame = 0;
    let last = 0;
    let visible = true;
    const observer = new IntersectionObserver((entries) => { visible = entries[0]?.isIntersecting ?? true; });
    observer.observe(target);
    const resize = new ResizeObserver(() => { dirty = true; });
    resize.observe(target);
    const loop = (now: number) => {
      frame = requestAnimationFrame(loop);
      // 30 quadros bastam; parado, escondido ou fora da tela, não desenha.
      if (now - last < 32 || !visible || document.hidden || !skin) return;
      const still = document.documentElement.dataset.motion === "reduced";
      const turning = !still && !view.held && !view.touched;
      const moving = !still && (turning || swing > 0 || (look?.items.some(Boolean) ?? false));
      if (!moving && !dirty) return;
      if (turning) view.yaw = 0.35 + Math.sin(now / 1600) * 0.45;
      last = now;
      dirty = false;
      const ratio = Math.min(2, window.devicePixelRatio || 1);
      const width = Math.round(target.clientWidth * ratio);
      const height = Math.round(target.clientHeight * ratio);
      if (target.width !== width || target.height !== height) {
        target.width = width;
        target.height = height;
      }
      const camera: Camera = {
        yaw: view.yaw,
        pitch: view.pitch,
        centerY: look?.items[2] ? 5 : 8,
        spanY: look?.items[2] ? 44 : 37,
        spanX: look?.items[1] ? 46 : look?.items[5] ? 32 : 20,
      };
      // Os membros balançam junto com os cosméticos: mais rápido e mais largo correndo.
      const ticks = still ? 0 : now / 50;
      const pose = { phase: ticks * 0.6662 * (0.45 + 0.35 * swing), amount: still ? 0 : swing * 0.75 };
      drawScene(target, skin, dress(look, ticks, swing), camera, false, pose);
    };
    frame = requestAnimationFrame(loop);
    return () => {
      cancelAnimationFrame(frame);
      observer.disconnect();
      resize.disconnect();
    };
  });

  function turn(dx: number, dy: number): void {
    view.yaw += dx * 0.012;
    view.pitch = Math.max(-0.5, Math.min(0.6, view.pitch + dy * 0.006));
    view.touched = true;
    dirty = true;
  }
</script>

<!-- svelte-ignore a11y_no_interactive_element_to_noninteractive_role -->
<canvas
  bind:this={canvas}
  class="skin-viewer"
  role="img"
  aria-label={label}
  tabindex="0"
  onpointerdown={(e) => { view.held = true; e.currentTarget.setPointerCapture(e.pointerId); }}
  onpointerup={() => { view.held = false; }}
  onpointercancel={() => { view.held = false; }}
  onpointermove={(e) => { if (view.held) turn(e.movementX, e.movementY); }}
  onkeydown={(e) => {
    if (e.key === "ArrowLeft") turn(-25, 0);
    if (e.key === "ArrowRight") turn(25, 0);
  }}
></canvas>

<style>
  .skin-viewer { width: 100%; height: 100%; display: block; cursor: grab; touch-action: none; }
  .skin-viewer:active { cursor: grabbing; }
</style>
