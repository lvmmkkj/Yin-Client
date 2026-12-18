<script lang="ts">
  import { onMount } from "svelte";
  import { api, type VersionCatalogEntry } from "../lib/bridge";
  import { errorText } from "../lib/util";
  import { go } from "../lib/nav";
  import { installLoader, LOADER_NAME, YIN_VERSIONS, type LoaderChoice } from "../lib/yin";
  import Icon from "../components/Icon.svelte";
  import PageHead from "../components/PageHead.svelte";
  import LoaderPicker from "../components/LoaderPicker.svelte";
  import YinToggle from "../components/YinToggle.svelte";

  type VersionFilter = "popular" | "release" | "snapshot" | "old" | "all";
  const FILTERS: Array<{ id: VersionFilter; label: string }> = [
    { id: "popular", label: "Populares" },
    { id: "release", label: "Lançamentos" },
    { id: "snapshot", label: "Snapshots" },
    { id: "old", label: "Antigas" },
    { id: "all", label: "Todas" },
  ];

  let catalog = $state<VersionCatalogEntry[]>([]);
  let filter = $state<VersionFilter>("popular");
  let query = $state("");
  let name = $state("");
  let version = $state("1.8.9");
  let choice = $state<LoaderChoice>({ loader: null, version: "" });
  let useYin = $state(true);
  let progress = $state<string | null>(null);
  let error = $state<string | null>(null);
  const busy = $derived(progress !== null);

  onMount(() => {
    api.versionCatalog().then((res) => {
      catalog = res.versions;
      if (!res.versions.some((v) => v.id === version)) version = res.versions[0]?.id ?? "";
    }).catch((e: unknown) => (error = errorText(e)));
    api.getSettings().then((s) => (useYin = s.installYin)).catch(() => undefined);
  });

  const filtered = $derived.by(() => {
    const q = query.trim().toLowerCase();
    return catalog.filter((entry) => {
      if (q && !entry.id.toLowerCase().includes(q)) return false;
      if (q && filter === "popular") return true;
      if (filter === "popular") return entry.popular || entry.id in YIN_VERSIONS;
      if (filter === "release") return entry.type === "release";
      if (filter === "snapshot") return entry.type === "snapshot";
      if (filter === "old") return entry.type === "old_beta" || entry.type === "old_alpha";
      return true;
    });
  });

  $effect(() => {
    if (filtered.length > 0 && !filtered.some((v) => v.id === version)) version = filtered[0]!.id;
  });

  /** A versão só vale se estiver na lista visível; uma busca sem resultado não cria a instância escondida. */
  const visible = $derived(filtered.some((v) => v.id === version));
  const suffix = (t: string) => (t === "snapshot" ? " (snapshot)" : t === "old_beta" ? " (beta)" : t === "old_alpha" ? " (alpha)" : "");

  async function create(): Promise<void> {
    if (!name.trim()) { error = "Dê um nome para a instância."; return; }
    if (!version || !visible) { error = "Escolha uma versão do Minecraft."; return; }
    error = null;
    let created = false;
    try {
      progress = "Criando a instância…";
      const instance = await api.createInstance(name.trim(), version, useYin);
      created = true;
      if (choice.loader) {
        progress = `Instalando ${LOADER_NAME[choice.loader]} ${choice.version}. Pode levar alguns minutos.`;
        await installLoader(instance.id, choice.loader, choice.version);
      }
      go("instances");
    } catch (e) {
      error = created ? `${errorText(e)} A instância foi criada; instale o loader em Configurar → Mods.` : errorText(e);
    } finally {
      progress = null;
    }
  }
</script>

<section class="stack">
  <button class="link" onclick={() => go("instances")} disabled={busy}><Icon name="back" /> Versões</button>
  <PageHead title="Nova instância" hue={150} seed={21} />

  <div class="card stack form">
    <div class="row">
      <label class="field">Nome
        <!-- svelte-ignore a11y_autofocus -->
        <input bind:value={name} maxlength="40" placeholder="Ex.: PvP 1.8.9" autofocus disabled={busy} />
      </label>
      <label class="field">Versão do Minecraft
        <select bind:value={version} disabled={busy || filtered.length === 0}>
          {#if filtered.length === 0}<option value="">Nenhuma versão encontrada</option>{/if}
          {#each filtered as v (v.id)}<option value={v.id}>{v.id}{suffix(v.type)}</option>{/each}
        </select>
      </label>
    </div>

    <div class="tools">
      <div class="inline" role="group" aria-label="Filtrar versões">
        {#each FILTERS as item (item.id)}
          <button type="button" class="chip" class:active={filter === item.id} onclick={() => (filter = item.id)} disabled={busy}>{item.label}</button>
        {/each}
      </div>
      <input type="search" bind:value={query} placeholder="Buscar versão (ex.: 1.12.2, 24w14a)" disabled={busy} />
    </div>

    <h2>Como você quer jogar?</h2>
    <LoaderPicker minecraftVersion={version} vanilla disabled={busy} bind:value={choice} />
    <YinToggle {version} loader={choice.loader ?? "vanilla"} checked={useYin} disabled={busy} onchange={(on) => (useYin = on)} />

    {#if error}<p class="alert error">{error}</p>{/if}
    {#if progress}<p class="alert info"><span class="spinner"></span> {progress}</p>{/if}
    <div class="foot">
      <button class="btn primary lg" onclick={() => void create()} disabled={busy || !version || !visible}>
        <Icon name="plus" /> {busy ? "Criando…" : "Criar instância"}
      </button>
    </div>
  </div>
</section>

<style>
  .form { padding: var(--s-5); gap: var(--s-4); }
  .row { display: grid; grid-template-columns: repeat(auto-fit, minmax(14rem, 1fr)); gap: var(--s-3); }
  .tools { display: flex; flex-wrap: wrap; align-items: center; justify-content: space-between; gap: var(--s-2); }
  .tools input { max-width: 20rem; }
  .foot { display: flex; justify-content: flex-end; }
</style>
