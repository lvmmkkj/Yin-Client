<script lang="ts">
  import { api } from "../lib/bridge";

  /** Rosto da skin (e a camada do chapéu) em um quadrado pequeno. */
  let { uuid, revision, name }: { uuid: string; revision: number; name: string } = $props();
  let url = $state<string | null>(null);
  $effect(() => {
    void revision;
    let cancelled = false;
    void api.accountSkin(uuid).catch(() => null).then((skin) => { if (!cancelled) url = skin?.dataUrl ?? null; });
    return () => { cancelled = true; };
  });
</script>

{#if url}
  <span class="face" style:background-image={`url(${url}), url(${url})`} aria-hidden="true"></span>
{:else}
  <span class="face letter" aria-hidden="true">{name.slice(0, 1).toUpperCase()}</span>
{/if}

<style>
  .face {
    width: 40px; height: 40px; flex-shrink: 0; border-radius: var(--r-sm);
    image-rendering: pixelated; background-repeat: no-repeat; background-color: var(--layer);
    background-size: 320px auto; background-position: -200px -40px, -40px -40px;
  }
  .letter { display: grid; place-items: center; background: var(--accent-soft); color: var(--accent); font-weight: 600; }
</style>
