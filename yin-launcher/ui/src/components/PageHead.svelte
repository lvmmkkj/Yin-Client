<script lang="ts">
  import type { Snippet } from "svelte";
  import SceneArt from "./SceneArt.svelte";

  /** Cabeçalho de cada tela: título, texto e ações. Com "Imagens no topo" ligado, ganha a paisagem. */
  let { title, text, hue = 220, seed = 1, image, children }: {
    title: string; text?: string; hue?: number; seed?: number; image?: string; children?: Snippet;
  } = $props();
</script>

<header class="head">
  <div class="art" aria-hidden="true">
    <SceneArt {seed} {hue} />
    {#if image}<img src={image} alt="" />{/if}
  </div>
  <div class="text">
    <h1>{title}</h1>
    {#if text}<p class="muted">{text}</p>{/if}
  </div>
  {#if children}<div class="actions">{@render children()}</div>{/if}
</header>

<style>
  .head {
    position: relative; overflow: hidden;
    display: flex; align-items: flex-end; justify-content: space-between; flex-wrap: wrap; gap: var(--s-3);
    min-height: 7.5rem; padding: var(--s-5);
    border-radius: var(--r-lg); border: 1px solid var(--line);
  }
  .art { position: absolute; inset: 0; }
  .art::after { content: ""; position: absolute; inset: 0; background: linear-gradient(90deg, rgba(6, 9, 15, 0.85), rgba(6, 9, 15, 0.25)); }
  .art img { position: absolute; right: 0; top: 0; height: 100%; width: 45%; object-fit: cover; opacity: 0.55; mask-image: linear-gradient(90deg, transparent, #000 60%); }
  .text, .actions { position: relative; }
  .text { color: #fff; }
  .text p { color: rgba(255, 255, 255, 0.75); margin-top: var(--s-1); }
  .actions { display: flex; gap: var(--s-2); flex-wrap: wrap; }
  :global(:root[data-banners="off"]) .head { min-height: 0; padding: 0 0 var(--s-2); border: 0; border-radius: 0; }
  :global(:root[data-banners="off"]) .art { display: none; }
  :global(:root[data-banners="off"]) .text { color: var(--text); }
  :global(:root[data-banners="off"]) .text p { color: var(--text-2); }
</style>
