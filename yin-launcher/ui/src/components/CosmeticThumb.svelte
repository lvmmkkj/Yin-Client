<script lang="ts">
  import type { Style } from "../lib/skin/catalog";
  import { drawScene, type Skin } from "../lib/skin/render";
  import { dress, thumbLook, thumbnailCamera } from "../lib/skin/view";

  let { slot, item, style, color, detail, skin }: {
    slot: number; item: number; style: Style; color: string; detail: string; skin: Skin | null;
  } = $props();
  let canvas: HTMLCanvasElement;

  $effect(() => {
    canvas.width = canvas.height = 112;
    const onHead = slot === 2 || slot === 3;
    drawScene(canvas, onHead ? skin : null, dress(thumbLook(slot, item, style, color, detail), 20), thumbnailCamera(slot, item), onHead);
  });
</script>

<canvas bind:this={canvas} class="thumb" aria-hidden="true"></canvas>

<style>
  .thumb { width: 100%; aspect-ratio: 1; display: block; }
</style>
