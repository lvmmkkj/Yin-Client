<script lang="ts">
  import { Search, Trash2, Download } from "@lucide/svelte";
  import { api, type InstalledModView, type ModHit, type ModVersionView } from "../lib/bridge";
  import { errorText, instanceLabel } from "../lib/util";
  import { chosenInstance, instances } from "../lib/play";
  import { instanceLoader, LOADER_NAME, YIN_VERSIONS } from "../lib/yin";
  import { settings } from "../lib/settings";
  import { conflictFor, conflictList } from "../lib/compat";
  import { showToast } from "../lib/toast";
  import { go } from "../lib/nav";
  import Head from "../components/Head.svelte";
  import Toggle from "../components/Toggle.svelte";

  let installed = $state<InstalledModView[]>([]);
  let hits = $state<ModHit[]>([]);
  let totalHits = $state(0);
  let pageSize = $state(20);
  let page = $state(1);
  let query = $state("");
  let tab = $state<"installed" | "catalog">("installed");
  let pending = $state<string | null>(null);
  let searching = $state(false);
  let error = $state<string | null>(null);

  const instance = $derived($instances?.find((i) => i.id === $chosenInstance));
  // Sem loader próprio, um perfil com o Yin Client ligado roda no loader do client.
  const loader = $derived(
    !instance ? null : instanceLoader(instance) ?? ((instance.useYin ?? $settings?.installYin ?? true) ? YIN_VERSIONS[instance.minecraftVersion] ?? null : null),
  );
  let picking = $state<{ projectId: string; versions: ModVersionView[] | null } | null>(null);

  function pickVersion(projectId: string): void {
    if (picking?.projectId === projectId) { picking = null; return; }
    picking = { projectId, versions: null };
    void api.modVersions($chosenInstance, projectId)
      .then((versions) => { if (picking?.projectId === projectId) picking = { projectId, versions }; })
      .catch((e: unknown) => { picking = null; error = errorText(e); });
  }
  const mine = $derived(installed.filter((m) => m.title.toLowerCase().includes(query.trim().toLowerCase())));
  const pages = $derived(Math.max(1, Math.ceil(totalHits / pageSize)));

  $effect(() => {
    const id = $chosenInstance;
    installed = [];
    error = null;
    page = 1;
    picking = null;
    if (!id) return;
    let cancelled = false;
    api.installedMods(id).then((list) => { if (!cancelled) installed = list; }).catch((e: unknown) => { if (!cancelled) error = errorText(e); });
    return () => { cancelled = true; };
  });

  // A busca só roda no catálogo, com uma pausa curta na digitação; respostas antigas são descartadas.
  $effect(() => {
    if (tab !== "catalog" || !instance || !loader) return;
    const params = { query, gameVersion: instance.minecraftVersion, loader, page };
    const id = instance.id;
    let cancelled = false;
    const timer = setTimeout(() => {
      searching = true;
      error = null;
      api.searchMods(id, params).then((r) => {
        if (cancelled) return;
        hits = r.hits;
        totalHits = r.totalHits;
        pageSize = r.pageSize;
      }).catch((e: unknown) => { if (!cancelled) error = errorText(e); })
        .finally(() => { if (!cancelled) searching = false; });
    }, 300);
    return () => { cancelled = true; clearTimeout(timer); };
  });

  async function run(projectId: string, action: () => Promise<InstalledModView[]>, done: string): Promise<void> {
    pending = projectId;
    error = null;
    try {
      installed = await action();
      showToast(done);
    } catch (e) {
      error = errorText(e);
    } finally {
      pending = null;
    }
  }

  const warn = (title: string, file: string) => (instance && loader ? conflictFor(instance, loader, title, file)?.why : undefined);
</script>

<section class="space-y-4">
  <Head title="Addons & Modpacks" text="Ative ou instale mods extras pelo launcher antes de abrir o jogo.">
    <div class="relative sm:w-64">
      <Search class="w-3.5 h-3.5 text-slate-400 absolute left-3 top-1/2 -translate-y-1/2" />
      <input bind:value={query} oninput={() => (page = 1)} placeholder="Buscar addon..." class="field-input !pl-8" />
    </div>
  </Head>

  <div class="flex flex-wrap items-center justify-between gap-2">
    <div class="flex items-center gap-1.5">
      <button type="button" class="px-3 py-1.5 rounded-lg text-xs font-semibold {tab === 'installed' ? 'accent-bg-soft border accent-border text-white' : 'btn-ghost text-slate-300'}" onclick={() => (tab = "installed")}>Instalados ({installed.length})</button>
      <button type="button" class="px-3 py-1.5 rounded-lg text-xs font-semibold {tab === 'catalog' ? 'accent-bg-soft border accent-border text-white' : 'btn-ghost text-slate-300'}" onclick={() => (tab = "catalog")}>Buscar novos</button>
    </div>
    <select bind:value={$chosenInstance} class="field-input !w-64" aria-label="Perfil">
      {#each $instances ?? [] as i (i.id)}<option value={i.id}>{instanceLabel(i)}</option>{/each}
    </select>
  </div>

  {#if error}<p class="notice notice-error select-text">{error}</p>{/if}
  {#if instance && loader && conflictList(instance, loader)}
    <p class="notice notice-info">Mods que podem atrapalhar o Yin Client (troca de conta, zoom, capas, HUD repetido) aparecem com um aviso em amarelo.</p>
  {/if}

  {#if !instance}
    <p class="notice notice-info">Crie um perfil em <button type="button" class="underline" onclick={() => go("versions")}>Versões</button> para instalar mods.</p>
  {:else if !loader}
    <p class="notice notice-info">O perfil {instance.name} não tem loader de mods. Instale um em <button type="button" class="underline" onclick={() => go("profiles")}>Perfis</button>.</p>
  {:else if tab === "installed"}
    {#if installed.length}
      <div class="flex justify-end">
        <button type="button" class="btn-ghost px-3 py-1.5 rounded-lg text-xs font-semibold text-white" disabled={pending !== null}
          onclick={() => void run("*", () => api.updateMods(instance!.id), "Mods atualizados")}>{pending === "*" ? "Atualizando..." : "Atualizar todos"}</button>
      </div>
    {/if}
    <div class="grid grid-cols-2 gap-3">
      {#each mine as m (m.projectId)}
        <div class="glass-card rounded-2xl p-4 flex items-center justify-between gap-3">
          <div class="min-w-0">
            <div class="flex items-center gap-2">
              <span class="text-sm font-bold text-white truncate">{m.title}</span>
              <span class="text-[10px] font-mono-num text-slate-400 truncate">v{m.versionNumber}</span>
            </div>
            <div class="text-[10px] uppercase tracking-wider accent-text mt-0.5">{m.dependency ? "Dependência" : LOADER_NAME[loader]}</div>
            {#if warn(m.title, m.fileName)}<p class="text-[11px] text-amber-300 mt-1 leading-snug">{warn(m.title, m.fileName)}</p>{/if}
          </div>
          <div class="flex items-center gap-2 shrink-0">
            <button type="button" class="btn-ghost p-1.5 rounded-lg text-slate-400" aria-label="Remover {m.title}" disabled={pending !== null} onclick={() => void run(m.projectId, () => api.removeMod(instance!.id, m.projectId), `${m.title} removido`)}><Trash2 class="w-3.5 h-3.5" /></button>
            <Toggle on={m.enabled !== false} label="Alternar {m.title}" disabled={pending !== null}
              onchange={(on) => void run(m.projectId, () => api.setModEnabled(instance!.id, m.projectId, on), `${m.title} ${on ? "ativado" : "desativado"}`)} />
          </div>
        </div>
      {:else}
        <p class="notice notice-info col-span-2">{installed.length ? "Nenhum addon com esse nome." : "Nenhum mod instalado. Use Buscar novos."}</p>
      {/each}
    </div>
  {:else}
    {#if searching && hits.length === 0}<p class="text-xs text-slate-500">Buscando...</p>{/if}
    <div class="grid grid-cols-2 gap-3">
      {#each hits as h (h.projectId)}
        {@const has = installed.some((m) => m.projectId === h.projectId)}
        <div class="glass-card rounded-2xl p-4 flex flex-wrap items-center justify-between gap-3">
          <div class="flex items-center gap-3 min-w-0 flex-1">
            {#if h.iconUrl}<img src={h.iconUrl} alt="" loading="lazy" class="w-10 h-10 rounded-xl shrink-0" />
            {:else}<div class="w-10 h-10 rounded-xl bg-slate-800 border border-white/15 flex items-center justify-center text-xs font-bold accent-text shrink-0">{h.title.slice(0, 2).toUpperCase()}</div>{/if}
            <div class="min-w-0">
              <div class="text-sm font-bold text-white truncate">{h.title}</div>
              <div class="text-[10px] uppercase tracking-wider accent-text mt-0.5 truncate">{h.author}</div>
              <p class="text-xs text-slate-400 mt-1 leading-snug line-clamp-2">{h.description}</p>
              {#if warn(h.title, "")}<p class="text-[11px] text-amber-300 mt-1 leading-snug">{warn(h.title, "")}</p>{/if}
            </div>
          </div>
          <button type="button" class="{has ? 'btn-ghost text-slate-400' : 'btn-play'} px-3 py-1.5 rounded-lg text-[11px] font-bold flex items-center gap-1.5 shrink-0" disabled={has || pending !== null}
            onclick={() => void run(h.projectId, () => api.installMod(instance!.id, h.projectId), `${h.title} instalado`)}>
            <Download class="w-3 h-3" /> {has ? "Instalado" : pending === h.projectId ? "..." : "Instalar"}
          </button>
          {#if !has}
            <button type="button" class="btn-ghost px-2.5 py-1.5 rounded-lg text-[11px] text-slate-300 shrink-0" aria-expanded={picking?.projectId === h.projectId} onclick={() => pickVersion(h.projectId)}>Versões</button>
          {/if}
          {#if picking?.projectId === h.projectId && !has}
            {#if picking.versions === null}
              <p class="w-full text-[11px] text-slate-500">Buscando versões...</p>
            {:else}
              <select class="field-input font-mono-num" aria-label="Versão de {h.title}" disabled={pending !== null || picking.versions.length === 0}
                onchange={(e) => { const id = e.currentTarget.value; picking = null; void run(h.projectId, () => api.installMod(instance!.id, h.projectId, id), `${h.title} instalado`); }}>
                <option value="">{picking.versions.length ? "Escolha a versão para instalar" : "Nenhuma versão compatível"}</option>
                {#each picking.versions as v (v.id)}<option value={v.id}>{v.versionNumber}{v.versionType === "release" ? "" : ` (${v.versionType})`}</option>{/each}
              </select>
            {/if}
          {/if}
        </div>
      {/each}
    </div>
    {#if pages > 1}
      <div class="flex items-center justify-center gap-3 text-xs text-slate-400">
        <button type="button" class="btn-ghost px-3 py-1.5 rounded-lg text-white" disabled={page <= 1} onclick={() => (page -= 1)}>Anterior</button>
        <span class="font-mono-num">{page} / {pages}</span>
        <button type="button" class="btn-ghost px-3 py-1.5 rounded-lg text-white" disabled={page >= pages} onclick={() => (page += 1)}>Próxima</button>
      </div>
    {/if}
  {/if}
</section>
