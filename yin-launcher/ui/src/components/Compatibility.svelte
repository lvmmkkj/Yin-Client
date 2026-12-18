<script lang="ts">
  import type { InstalledModView, InstanceView, LoaderId } from "../lib/bridge";
  import { conflictFor, conflictList } from "../lib/compat";

  let { instance, loader, mods }: { instance: InstanceView; loader: LoaderId; mods: InstalledModView[] } = $props();
  const list = $derived(conflictList(instance, loader));
  const found = $derived(mods
    .filter((m) => m.enabled !== false)
    .map((m) => ({ mod: m, conflict: conflictFor(instance, loader, m.title, m.fileName) }))
    .filter((entry) => entry.conflict));
</script>

{#if !list}
  <p class="alert info">O Yin Client não tem versão para este loader e esta versão do Minecraft.</p>
{:else}
  {#each found as { mod, conflict } (mod.fileName)}
    <p class="alert warn"><strong>{mod.title}</strong> pode dar conflito com o Yin Client. {conflict!.why}</p>
  {/each}
  <details class="compat">
    <summary class="small muted">Mods que podem dar conflito com o Yin Client</summary>
    <ul>
      {#each list as c (c.name)}<li><strong>{c.name}</strong><span class="muted">{c.why}</span></li>{/each}
    </ul>
    <p class="xs faint">Combinações não testadas uma a uma. Mods colocados na pasta à mão não são verificados.</p>
  </details>
{/if}

<style>
  .compat { padding: var(--s-2) var(--s-3); border-radius: var(--r-md); background: var(--layer); }
  summary { cursor: pointer; }
  ul { margin: var(--s-2) 0; padding: 0; list-style: none; display: grid; gap: var(--s-1); }
  li { display: flex; flex-direction: column; font-size: var(--fs-sm); }
</style>
