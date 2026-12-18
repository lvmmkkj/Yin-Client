<script lang="ts">
  import { onMount } from "svelte";
  import { api, type InstanceView } from "../lib/bridge";
  import { errorText, formatLastPlayed, formatPlaytime, LOADER_LABEL, playWithDefaultAccount, versionHue } from "../lib/util";
  import { go } from "../lib/nav";
  import { running } from "../lib/running";
  import Icon from "../components/Icon.svelte";
  import LoaderIcon from "../components/LoaderIcon.svelte";
  import PageHead from "../components/PageHead.svelte";
  import SceneArt from "../components/SceneArt.svelte";

  let list = $state<InstanceView[] | null>(null);
  let error = $state<string | null>(null);
  let notice = $state<string | null>(null);
  let launching = $state<string | null>(null);
  let query = $state("");

  onMount(() => { api.listInstances().then((l) => (list = l)).catch((e: unknown) => (error = errorText(e))); });

  const shown = $derived((list ?? []).filter((i) => `${i.name} ${i.minecraftVersion} ${i.loader}`.toLowerCase().includes(query.trim().toLowerCase())));

  async function launch(inst: InstanceView): Promise<void> {
    error = null;
    notice = null;
    launching = inst.id;
    try {
      const message = await playWithDefaultAccount(inst);
      if (message === null) return go("accounts");
      notice = message;
      list = await api.listInstances();
    } catch (e) {
      error = errorText(e);
    } finally {
      launching = null;
    }
  }
</script>

<section class="stack">
  <PageHead title="Versões" text="Suas instâncias do Minecraft, cada uma com mods, mundos e ajustes próprios." hue={215} seed={7}>
    <button class="btn primary lg" onclick={() => go("new")}><Icon name="plus" /> Nova instância</button>
  </PageHead>

  {#if error}<p class="alert error">{error}</p>{/if}
  {#if notice}<p class="alert info">{notice}</p>{/if}

  {#if list === null && !error}
    <div class="grid">{#each [0, 1, 2] as n (n)}<div class="skeleton" style="height:13rem"></div>{/each}</div>
  {:else if list?.length === 0}
    <div class="empty card">
      <div class="empty-icon"><Icon name="box" /></div>
      <h2>Nenhuma instância ainda</h2>
      <p>Crie uma instância para começar.</p>
      <button class="btn primary" onclick={() => go("new")}><Icon name="plus" /> Criar a primeira</button>
    </div>
  {:else}
    {#if (list?.length ?? 0) > 6}<input type="search" bind:value={query} placeholder="Buscar instância" aria-label="Buscar instância" class="search" />{/if}
    <div class="grid">
      {#each shown as inst (inst.id)}
        <article class="tile-card glass">
          <div class="art">
            <SceneArt seed={versionHue(inst.minecraftVersion) + inst.name.length} hue={versionHue(inst.minecraftVersion)} />
            <span class="ver">{inst.minecraftVersion}</span>
            <span class="chip loader"><LoaderIcon loader={inst.loader} />{LOADER_LABEL[inst.loader]}</span>
          </div>
          <div class="body">
            <h2 title={inst.name}>{inst.name}</h2>
            <p class="xs muted meta"><Icon name="clock" /> {formatPlaytime(inst.playtimeMinutes)} · {formatLastPlayed(inst.lastPlayed)}</p>
            <div class="inline">
              <button class="btn primary grow" onclick={() => void launch(inst)} disabled={launching !== null || $running.has(inst.id)}>
                <Icon name="play" /> {launching === inst.id ? "Abrindo…" : $running.has(inst.id) ? "Em jogo" : "Jogar"}
              </button>
              <button class="btn" onclick={() => go("instance", inst.id)}><Icon name="sliders" /> Configurar</button>
            </div>
          </div>
        </article>
      {/each}
    </div>
  {/if}
</section>

<style>
  .search { max-width: 22rem; }
  .grid { display: grid; grid-template-columns: repeat(auto-fill, minmax(15.5rem, 1fr)); gap: var(--s-3); }
  .tile-card { overflow: hidden; border-radius: var(--r-lg); transition: transform var(--t-base) var(--ease), border-color var(--t-fast); }
  .tile-card:hover { transform: translateY(-2px); border-color: var(--line-strong); }
  .art { position: relative; height: 6.5rem; }
  .ver { position: absolute; left: var(--s-3); bottom: var(--s-2); font-weight: 600; color: #fff; font-size: var(--fs-lg); text-shadow: 0 2px 8px rgba(0, 0, 0, 0.6); }
  .loader { position: absolute; right: var(--s-2); top: var(--s-2); background: rgba(0, 0, 0, 0.55); color: #fff; backdrop-filter: blur(6px); }
  .body { padding: var(--s-3) var(--s-4) var(--s-4); display: flex; flex-direction: column; gap: var(--s-2); }
  h2 { overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
  .meta { display: flex; align-items: center; gap: var(--s-1); }
  .meta :global(svg) { width: 1em; height: 1em; }
</style>
