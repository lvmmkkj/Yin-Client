<script lang="ts">
  import { untrack } from "svelte";
  import { api, type LoaderId, type LoaderVersionsView } from "../lib/bridge";
  import { LOADER_IDS, LOADER_NAME, type LoaderChoice } from "../lib/yin";
  import LoaderIcon from "./LoaderIcon.svelte";

  /**
   * Uma única lista com o que existe para a versão do jogo: só aparecem os loaders que têm
   * versão publicada para ela. Com `vanilla`, entra também a opção sem mods.
   */
  let { minecraftVersion, vanilla = false, disabled = false, value = $bindable() }: {
    minecraftVersion: string; vanilla?: boolean; disabled?: boolean; value: LoaderChoice;
  } = $props();

  let found = $state<Partial<Record<LoaderId, LoaderVersionsView>> | null>(null);
  let failed = $state(false);

  $effect(() => {
    const version = minecraftVersion;
    if (!version) return;
    let cancelled = false;
    untrack(() => {
      found = null;
      failed = false;
      value = { loader: null, version: "" };
    });
    void Promise.allSettled(LOADER_IDS.map((id) => api.listLoaderVersions(id, version))).then((results) => {
      if (cancelled) return;
      const next: Partial<Record<LoaderId, LoaderVersionsView>> = {};
      results.forEach((r, i) => {
        if (r.status === "fulfilled" && r.value.versions.length > 0) next[LOADER_IDS[i]!] = r.value;
      });
      failed = results.some((r) => r.status === "rejected");
      found = next;
    });
    return () => { cancelled = true; };
  });

  const versions = $derived(value.loader ? found?.[value.loader]?.versions ?? [] : []);
  const available = $derived(found ? LOADER_IDS.filter((id) => found![id]) : []);
</script>

<div class="stack">
  <div class="grid" role="radiogroup" aria-label="Como jogar">
    {#if vanilla}
      <button type="button" role="radio" aria-checked={value.loader === null} class="choice" class:selected={value.loader === null} {disabled} onclick={() => (value = { loader: null, version: "" })}>
        <LoaderIcon loader="vanilla" /><strong>Vanilla</strong><span class="xs muted">Sem outros mods</span>
      </button>
    {/if}
    {#each available as id (id)}
      <button type="button" role="radio" aria-checked={value.loader === id} class="choice" class:selected={value.loader === id} {disabled}
        onclick={() => (value = { loader: id, version: found![id]!.recommended ?? found![id]!.versions[0]! })}>
        <LoaderIcon loader={id} /><strong>{LOADER_NAME[id]}</strong>
      </button>
    {/each}
    {#if !found}<div class="choice skeleton small muted">Procurando loaders para {minecraftVersion}…</div>{/if}
  </div>
  {#if found && available.length === 0 && !failed}<p class="muted small">Nenhum loader de mods tem versão para o Minecraft {minecraftVersion}.</p>{/if}
  {#if failed}<p class="muted small">Algum loader não respondeu; confira a internet para ver a lista completa.</p>{/if}
  {#if value.loader}
    <label class="field version">
      Versão do {LOADER_NAME[value.loader]}
      <select bind:value={value.version} {disabled}>
        {#each versions as v, i (v)}<option value={v}>{v}{i === 0 ? " (mais nova)" : ""}</option>{/each}
      </select>
    </label>
  {/if}
</div>

<style>
  .grid { display: grid; grid-template-columns: repeat(auto-fill, minmax(8.5rem, 1fr)); gap: var(--s-2); }
  .choice {
    display: flex; flex-direction: column; align-items: center; gap: var(--s-1);
    padding: var(--s-3); border-radius: var(--r-md); min-height: 5.5rem; justify-content: center;
    background: var(--layer); border: 1px solid var(--line); cursor: pointer; text-align: center;
    transition: background var(--t-fast), border-color var(--t-fast);
  }
  .choice:hover:not(:disabled) { background: var(--layer-hover); }
  .choice.selected { border-color: var(--accent); background: var(--accent-soft); }
  .choice:disabled { opacity: 0.5; cursor: default; }
  .choice.skeleton { grid-column: 1 / -1; }
  .version { max-width: 20rem; }
</style>
