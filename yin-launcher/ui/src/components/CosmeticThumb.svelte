<script lang="ts" module>
  // Cabeça e rosto aparecem sempre no personagem padrão: o cabelo de algumas skins esconde o item.
  let mannequin: Promise<import("../lib/skin/render").Skin> | undefined;
</script>

<script lang="ts">
  import type { Style } from "../lib/skin/catalog";
  import { drawScene, loadSkin, type Skin } from "../lib/skin/render";
  import { dress, thumbLook, thumbnailCamera } from "../lib/skin/view";

  let { slot, item, style, color, detail }: {
    slot: number; item: number; style: Style; color: string; detail: string;
  } = $props();
  let skin = $state.raw<Skin | null>(null);
  void (mannequin ??= loadSkin(null)).then((loaded) => (skin = loaded));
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
