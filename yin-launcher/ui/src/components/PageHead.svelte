<script lang="ts">
  import type { Snippet } from "svelte";

  /**
   * Cabeçalho de cada tela: título grande, texto curto e ações à direita.
   * Com "Imagens no topo" ligado e uma imagem, ela aparece esmaecida atrás do título.
   */
  let { title, text, image, eyebrow, children }: {
    title: string; text?: string; image?: string; eyebrow?: string; children?: Snippet;
    /** Aceitos por compatibilidade; o cabeçalho não usa mais a paisagem. */
    hue?: number; seed?: number;
  } = $props();
</script>

<header class="head" class:with-image={Boolean(image)}>
  {#if image}<img class="photo" src={image} alt="" aria-hidden="true" />{/if}
  <div class="text">
    {#if eyebrow}<span class="eyebrow">{eyebrow}</span>{/if}
    <h1>{title}<span class="dot">.</span></h1>
    {#if text}<p>{text}</p>{/if}
  </div>
  {#if children}<div class="actions">{@render children()}</div>{/if}
</header>

<style>
  .head {
    position: relative; overflow: hidden;
    display: flex; align-items: flex-end; justify-content: space-between; flex-wrap: wrap; gap: var(--s-3);
    padding: var(--s-3) var(--s-1) var(--s-4); margin-bottom: var(--s-2);
    border-bottom: 1px solid var(--line);
  }
  .head.with-image {
    min-height: 8.5rem; padding: var(--s-5);
    border-radius: var(--r-lg); border: 1px solid var(--line); background: var(--glass); box-shadow: var(--highlight);
  }
  .photo {
    position: absolute; inset: 0; width: 100%; height: 100%; object-fit: cover; opacity: 0.4;
    mask-image: linear-gradient(90deg, transparent 15%, #000 85%);
  }
  .text, .actions { position: relative; }
  .text { display: flex; flex-direction: column; gap: var(--s-1); }
  h1 { font-size: clamp(1.9rem, 3.6vw, 3rem); font-weight: 600; letter-spacing: -0.04em; line-height: 1.05; }
  .dot { color: var(--accent); }
  .text, .actions { z-index: 1; }
  p { color: var(--text-2); font-size: var(--fs-sm); max-width: 38rem; }
  .actions { display: flex; gap: var(--s-2); flex-wrap: wrap; align-items: center; }
  :global(:root[data-banners="off"]) .photo { display: none; }
  :global(:root[data-banners="off"]) .head.with-image { min-height: 0; padding: var(--s-2) var(--s-1) var(--s-3); border: 0; background: none; box-shadow: none; }
</style>
