<script lang="ts">
  import { api, type InstalledModView, type InstanceView, type LoaderId, type ModHit, type ModSort, type ModVersionView } from "../lib/bridge";
  import { errorText } from "../lib/util";
  import { conflictFor } from "../lib/compat";
  import { LOADER_IDS, LOADER_NAME } from "../lib/yin";
  import Modal from "./Modal.svelte";
  import ModIcon from "./ModIcon.svelte";

  let { instance, loader, installedIds, oninstalled, onerror }: {
    instance: InstanceView; loader: LoaderId; installedIds: string[];
    oninstalled: (list: InstalledModView[]) => void; onerror: (message: string | null) => void;
  } = $props();

  const SORTS: Array<{ value: ModSort; label: string }> = [
    { value: "relevance", label: "Relevância" },
    { value: "downloads", label: "Mais baixados" },
    { value: "follows", label: "Mais seguidos" },
    { value: "updated", label: "Atualizados" },
    { value: "newest", label: "Mais novos" },
  ];
  const CATEGORIES: Array<{ value: string; label: string }> = [
    { value: "", label: "Todas as categorias" },
    { value: "optimization", label: "Otimização" },
    { value: "adventure", label: "Aventura" },
    { value: "technology", label: "Tecnologia" },
    { value: "magic", label: "Magia" },
    { value: "utility", label: "Utilidade" },
    { value: "decoration", label: "Decoração" },
    { value: "worldgen", label: "Geração de mundo" },
    { value: "mobs", label: "Criaturas" },
    { value: "equipment", label: "Equipamentos" },
    { value: "library", label: "Bibliotecas" },
    { value: "cursed", label: "Diversão" },
  ];
  const GAME_VERSIONS = ["1.21.4", "1.21.1", "1.21", "1.20.4", "1.20.1", "1.19.4", "1.18.2", "1.16.5", "1.12.2", "1.8.9"];

  const formatCount = (n: number) => new Intl.NumberFormat("pt-BR", { notation: "compact", maximumFractionDigits: 1 }).format(n);

  /** Números de página para a paginação: a atual e vizinhas, com as pontas sempre visíveis. */
  function pageWindow(current: number, total: number): Array<number | "…"> {
    const sorted = [...new Set([1, total, current - 1, current, current + 1])].filter((p) => p >= 1 && p <= total).sort((a, b) => a - b);
    const out: Array<number | "…"> = [];
    sorted.forEach((p, i) => {
      if (i > 0 && p - (sorted[i - 1] ?? p) > 1) out.push("…");
      out.push(p);
    });
    return out;
  }

  let query = $state("");
  // Os filtros começam na versão e no loader da instância e depois são livres.
  // svelte-ignore state_referenced_locally
  let gameVersion = $state(instance.minecraftVersion);
  // svelte-ignore state_referenced_locally
  let modLoader = $state<string>(loader);
  let category = $state("");
  let sort = $state<ModSort>("relevance");
  let page = $state(1);
  let hits = $state<ModHit[] | null>(null);
  let totalHits = $state(0);
  let pageSize = $state(20);
  let searching = $state(false);
  let installing = $state<string | null>(null);
  let versionsOf = $state<ModHit | null>(null);
  let versions = $state<ModVersionView[] | null>(null);
  let versionsError = $state<string | null>(null);
  let requestId = 0;

  // Qualquer filtro muda: volta para a primeira página.
  $effect(() => { void [query, gameVersion, modLoader, category, sort]; page = 1; });

  $effect(() => {
    // Pausa curta na digitação antes de buscar; respostas antigas são descartadas.
    const params = { query, gameVersion, loader: modLoader, category: category || undefined, sort, page };
    const id = ++requestId;
    const timer = setTimeout(() => {
      searching = true;
      api.searchMods(instance.id, params)
        .then((result) => {
          if (id !== requestId) return;
          hits = result.hits;
          totalHits = result.totalHits;
          pageSize = result.pageSize;
        })
        .catch((e: unknown) => { if (id === requestId) onerror(errorText(e)); })
        .finally(() => { if (id === requestId) searching = false; });
    }, 300);
    return () => clearTimeout(timer);
  });

  const totalPages = $derived(Math.max(1, Math.ceil(totalHits / pageSize)));

  async function install(hit: ModHit, versionId?: string): Promise<void> {
    installing = hit.projectId;
    onerror(null);
    try {
      oninstalled(await api.installMod(instance.id, hit.projectId, versionId));
      versionsOf = null;
    } catch (e) {
      onerror(errorText(e));
    } finally {
      installing = null;
    }
  }

  function openVersions(hit: ModHit): void {
    versionsOf = hit;
    versions = null;
    versionsError = null;
    api.modVersions(instance.id, hit.projectId).then((v) => (versions = v)).catch((e: unknown) => (versionsError = errorText(e)));
  }
</script>

<section class="stack">
  <div class="filters">
    <input class="q" type="search" bind:value={query} placeholder="Buscar mods por nome" aria-label="Buscar mods" />
    <select bind:value={gameVersion} aria-label="Versão do Minecraft">
      <option value="">Qualquer versão</option>
      {#each [...new Set([instance.minecraftVersion, ...GAME_VERSIONS])] as v (v)}<option value={v}>Minecraft {v}</option>{/each}
    </select>
    <select bind:value={modLoader} aria-label="Loader">
      <option value="">Qualquer loader</option>
      {#each LOADER_IDS as id (id)}<option value={id}>{LOADER_NAME[id]}</option>{/each}
    </select>
    <select bind:value={category} aria-label="Categoria">
      {#each CATEGORIES as c (c.value)}<option value={c.value}>{c.label}</option>{/each}
    </select>
    <select bind:value={sort} aria-label="Ordenar por">
      {#each SORTS as s (s.value)}<option value={s.value}>{s.label}</option>{/each}
    </select>
  </div>

  <div class="between xs muted">
    <span>{#if searching}<span class="spinner"></span> Buscando…{:else}{formatCount(totalHits)} mods encontrados{/if}</span>
    <span>Página {page} de {totalPages}</span>
  </div>

  {#if hits === null}
    <div class="grid">{#each [0, 1, 2, 3] as n (n)}<div class="skeleton" style="height:9rem"></div>{/each}</div>
  {:else}
    <div class="grid" class:dim={searching}>
      {#each hits as hit (hit.projectId)}
        {@const done = installedIds.includes(hit.projectId)}
        {@const conflict = conflictFor(instance, loader, hit.title, hit.slug)}
        <article class="mod tile">
          <div class="top">
            <ModIcon url={hit.iconUrl} title={hit.title} />
            <div class="title">
              <strong>{hit.title}</strong>
              <span class="xs muted">por {hit.author}</span>
              {#if conflict}<span class="chip warn" title={conflict.why}>Pode conflitar</span>{/if}
            </div>
          </div>
          <p class="xs muted desc">{hit.description}</p>
          <div class="between">
            <span class="xs faint">{formatCount(hit.downloads)} downloads</span>
            <div class="inline">
              <button class="btn ghost sm" onclick={() => openVersions(hit)} disabled={installing !== null}>Versões</button>
              <button class="btn sm" class:primary={!done} disabled={done || installing !== null} onclick={() => void install(hit)}>
                {done ? "Instalado" : installing === hit.projectId ? "Instalando…" : "Instalar"}
              </button>
            </div>
          </div>
        </article>
      {/each}
    </div>
    {#if hits.length === 0}<p class="muted">Nenhum mod com esses filtros. Tente outra busca ou mude os filtros.</p>{/if}
  {/if}

  {#if totalPages > 1}
    <nav class="pager" aria-label="Páginas de mods">
      <button class="btn sm" onclick={() => (page = 1)} disabled={page <= 1 || searching}>«</button>
      <button class="btn sm" onclick={() => (page = Math.max(1, page - 1))} disabled={page <= 1 || searching}>‹ Anterior</button>
      {#each pageWindow(page, totalPages) as p, i (`${p}-${i}`)}
        {#if p === "…"}<span class="faint">…</span>
        {:else}<button class="btn sm icon" class:primary={p === page} onclick={() => (page = p)} disabled={searching} aria-current={p === page ? "page" : undefined}>{p}</button>{/if}
      {/each}
      <button class="btn sm" onclick={() => (page = Math.min(totalPages, page + 1))} disabled={page >= totalPages || searching}>Próxima ›</button>
      <button class="btn sm" onclick={() => (page = totalPages)} disabled={page >= totalPages || searching}>»</button>
    </nav>
  {/if}
</section>

{#if versionsOf}
  {@const hit = versionsOf}
  <Modal title={`Versões de ${hit.title}`} onclose={() => { if (installing !== hit.projectId) versionsOf = null; }}>
    {#if versionsError}<p class="alert error">{versionsError}</p>{/if}
    {#if !versions && !versionsError}<p class="muted"><span class="spinner"></span> Buscando versões compatíveis…</p>{/if}
    {#if versions?.length === 0}<p class="muted">Nenhuma versão compatível com esta instância.</p>{/if}
    {#each versions ?? [] as v (v.id)}
      <div class="version tile">
        <div class="grow">
          <strong>{v.name || v.versionNumber}</strong>
          <div class="inline xs muted">
            <span>{v.versionNumber}</span>
            {#if v.versionType !== "release"}<span class="chip">{v.versionType}</span>{/if}
            {#if v.datePublished}<span>{new Date(v.datePublished).toLocaleDateString("pt-BR")}</span>{/if}
          </div>
        </div>
        <button class="btn primary sm" onclick={() => void install(hit, v.id)} disabled={installing === hit.projectId}>
          {installing === hit.projectId ? "Instalando…" : "Instalar esta"}
        </button>
      </div>
    {/each}
  </Modal>
{/if}

<style>
  .filters { display: grid; grid-template-columns: minmax(12rem, 2fr) repeat(4, minmax(8rem, 1fr)); gap: var(--s-2); }
  .grid { display: grid; grid-template-columns: repeat(auto-fill, minmax(17rem, 1fr)); gap: var(--s-3); transition: opacity var(--t-fast); }
  .grid.dim { opacity: 0.55; }
  .mod { display: flex; flex-direction: column; gap: var(--s-2); padding: var(--s-3); }
  .top { display: flex; gap: var(--s-3); min-width: 0; }
  .title { display: flex; flex-direction: column; align-items: flex-start; min-width: 0; }
  .title strong { overflow: hidden; text-overflow: ellipsis; white-space: nowrap; max-width: 100%; }
  .desc { flex: 1; display: -webkit-box; -webkit-line-clamp: 3; line-clamp: 3; -webkit-box-orient: vertical; overflow: hidden; }
  .pager { display: flex; flex-wrap: wrap; justify-content: center; align-items: center; gap: var(--s-1); }
  .version { display: flex; align-items: center; gap: var(--s-3); padding: var(--s-2) var(--s-3); }
  @media (max-width: 1000px) { .filters { grid-template-columns: 1fr 1fr; } .q { grid-column: 1 / -1; } }
</style>
