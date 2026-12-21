<script lang="ts">
  import { api } from "../lib/bridge";

  /** Rosto da skin (com o chapéu) em um quadrado; sem skin, as duas primeiras letras. */
  let { uuid, revision = 0, name, size = 36 }: { uuid: string; revision?: number; name: string; size?: number } = $props();
  let url = $state<string | null>(null);
  $effect(() => {
    void revision;
    let cancelled = false;
    void api.accountSkin(uuid).catch(() => null).then((skin) => { if (!cancelled) url = skin?.dataUrl ?? null; });
    return () => { cancelled = true; };
  });
</script>

{#if url}
  <span class="rounded-lg shrink-0 bg-no-repeat" aria-hidden="true"
    style="width:{size}px;height:{size}px;image-rendering:pixelated;background-image:url({url}),url({url});background-size:{size * 8}px auto;background-position:{-size * 5}px {-size}px,{-size}px {-size}px"></span>
{:else}
  <span class="rounded-lg shrink-0 bg-gradient-to-br from-slate-200 to-slate-500 text-slate-900 text-xs font-bold flex items-center justify-center" aria-hidden="true"
    style="width:{size}px;height:{size}px">{name.slice(0, 2).toUpperCase()}</span>
{/if}
